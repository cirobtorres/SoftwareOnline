import { NextResponse, type NextRequest } from "next/server";
import { clearSessionCookies, writeSessionCookies } from "@/lib/admin/cookies";
import {
  ACCESS_COOKIE,
  ADMIN_HOME_PATH,
  ADMIN_LOGIN_PATH,
  ErrorCode,
  NOT_FOUND_PATH,
  REFRESH_COOKIE,
  isPublicAdminPath,
} from "@/lib/admin/contract";
import { checkAccessToken, isAdmin } from "@/lib/admin/jwt";
import { clientInfoFrom } from "@/lib/admin/client-info";
import { refreshTokens } from "@/lib/admin/refresh";
import type { TokenPair } from "@/lib/admin/store-http";

/**
 * First barrier of the admin area (BFF handlers and the painel layout check again).
 *
 * Pages (/admin/**):
 *  - public pages pass; /admin with a valid session -> redirect to /admin/painel;
 *  - no session / not ADMIN -> rewrite to the real 404 (same body and status as an unknown URL;
 *    unknown /admin/* URLs go through this same logic, so nothing reveals which routes exist);
 *  - access token expired + refresh valid -> renewed HERE: new cookies on the response AND on
 *    the forwarded request, so Server Components / Route Handlers of this same request already
 *    see the new token;
 *  - a genuine admin session that can no longer be renewed (revoked, reuse detected) -> cookies
 *    cleared and redirect to /admin. "Genuine" = the expired access token still verifies, so a
 *    forged cookie never earns the redirect (it gets the 404).
 * BFF (/api/admin/**): same renewal; failures answer JSON 401 (with code) so the client fetch
 * wrapper can react. The answer is identical for every /api/admin/* path, existing or not.
 */
export async function proxy(request: NextRequest) {
  const { pathname } = request.nextUrl;
  const api = pathname.startsWith("/api/");

  if (isPublicAdminPath(pathname)) {
    if (!api && pathname.replace(/\/+$/, "") === ADMIN_LOGIN_PATH) return loginPage(request);
    return noIndex(NextResponse.next());
  }

  const session = await resolveSession(request);

  switch (session.kind) {
    case "admin":
      return noIndex(session.tokens ? forwardRenewed(request, session.tokens) : NextResponse.next());

    case "not-admin":
      return noIndex(api ? apiProblem(404, ErrorCode.NOT_FOUND, "Não encontrado.") : notFound(request));

    case "ended": {
      const response = api
        ? apiProblem(401, ErrorCode.SESSION_ENDED, "Faça login novamente.")
        : NextResponse.redirect(new URL(ADMIN_LOGIN_PATH, request.url));
      clearSessionCookies(response.cookies);
      return noIndex(response);
    }

    case "anonymous": {
      const response = api
        ? apiProblem(401, ErrorCode.UNAUTHENTICATED, "Faça login novamente.")
        : notFound(request);
      if (session.clear) clearSessionCookies(response.cookies);
      return noIndex(response);
    }
  }
}

export const config = {
  matcher: ["/admin/:path*", "/api/admin/:path*"],
};

// ---------------------------------------------------------------------------

type Resolution =
  | { kind: "admin"; tokens?: TokenPair } // tokens = renewed in this request
  | { kind: "not-admin" }
  | { kind: "ended" }
  // nothing usable: no cookie, forged cookie, or store-service unavailable (clear = false)
  | { kind: "anonymous"; clear: boolean };

async function resolveSession(request: NextRequest): Promise<Resolution> {
  const accessToken = request.cookies.get(ACCESS_COOKIE)?.value;
  const refreshToken = request.cookies.get(REFRESH_COOKIE)?.value;

  const check = await checkAccessToken(accessToken);
  if (check.status === "valid") return isAdmin(check.claims) ? { kind: "admin" } : { kind: "not-admin" };
  if (check.status === "expired" && !isAdmin(check.claims)) return { kind: "not-admin" };

  if (!refreshToken) return { kind: "anonymous", clear: Boolean(accessToken) };

  // Single-flight: parallel requests of this browser share one rotation (see lib/admin/refresh.ts)
  const outcome = await refreshTokens(refreshToken, clientInfoFrom(request.headers));

  if (outcome.ok) {
    const renewed = await checkAccessToken(outcome.tokens.accessToken);
    if (renewed.status !== "valid") return { kind: "anonymous", clear: true };
    return isAdmin(renewed.claims) ? { kind: "admin", tokens: outcome.tokens } : { kind: "not-admin" };
  }

  if (outcome.reason === "unavailable") return { kind: "anonymous", clear: false };

  // REFRESH_REUSE_DETECTED or invalid refresh: the session is over
  return check.status === "expired" ? { kind: "ended" } : { kind: "anonymous", clear: true };
}

/** /admin (login): an authenticated admin goes straight to the painel. */
async function loginPage(request: NextRequest) {
  const hasCookies = request.cookies.has(ACCESS_COOKIE) || request.cookies.has(REFRESH_COOKIE);
  if (!hasCookies) return noIndex(NextResponse.next());

  const session = await resolveSession(request);
  if (session.kind === "admin") {
    const response = NextResponse.redirect(new URL(ADMIN_HOME_PATH, request.url));
    if (session.tokens) writeSessionCookies(response.cookies, session.tokens);
    return noIndex(response);
  }

  const response = NextResponse.next();
  if (session.kind === "ended" || (session.kind === "anonymous" && session.clear)) {
    clearSessionCookies(response.cookies);
  }
  return noIndex(response);
}

/** Continues with the renewed tokens visible to the rest of THIS request and stored in the browser. */
function forwardRenewed(request: NextRequest, tokens: TokenPair) {
  request.cookies.set(ACCESS_COOKIE, tokens.accessToken);
  request.cookies.set(REFRESH_COOKIE, tokens.refreshToken);

  const headers = new Headers(request.headers);
  headers.set("cookie", request.cookies.toString());

  const response = NextResponse.next({ request: { headers } });
  writeSessionCookies(response.cookies, tokens);
  return response;
}

function notFound(request: NextRequest) {
  return NextResponse.rewrite(new URL(NOT_FOUND_PATH, request.url));
}

function apiProblem(status: number, code: string, detail: string) {
  return NextResponse.json({ title: "Erro", detail, code }, { status, headers: { "Cache-Control": "no-store" } });
}

function noIndex<T extends NextResponse>(response: T): T {
  response.headers.set("X-Robots-Tag", "noindex, nofollow");
  return response;
}
