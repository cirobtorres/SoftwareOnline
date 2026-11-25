import { cookies } from "next/headers";
import type { NextResponse } from "next/server";
import { ACCESS_COOKIE, ErrorCode } from "./contract";
import { problem } from "./http";
import { checkAccessToken, isAdmin, type AdminClaims } from "./jwt";

export type AdminSession = { accessToken: string; claims: AdminClaims };

/**
 * Second barrier (the proxy is the first). Route handlers and Server Components read the
 * cookie header that the proxy may have just rewritten, so a token renewed in this same
 * request is already visible here.
 */
export async function readAdminSession(): Promise<AdminSession | null> {
  const accessToken = (await cookies()).get(ACCESS_COOKIE)?.value;
  const check = await checkAccessToken(accessToken);
  return check.status === "valid" && isAdmin(check.claims) && accessToken
    ? { accessToken, claims: check.claims }
    : null;
}

export type RequireAdmin = { ok: true; session: AdminSession } | { ok: false; response: NextResponse };

/** For protected BFF handlers: 401 TOKEN_EXPIRED lets the client wrapper refresh and retry once. */
export async function requireAdmin(): Promise<RequireAdmin> {
  const accessToken = (await cookies()).get(ACCESS_COOKIE)?.value;
  const check = await checkAccessToken(accessToken);

  if (check.status === "valid" && accessToken) {
    return isAdmin(check.claims)
      ? { ok: true, session: { accessToken, claims: check.claims } }
      : { ok: false, response: problem(404, ErrorCode.NOT_FOUND, "Não encontrado.") };
  }
  if (check.status === "expired" && isAdmin(check.claims)) {
    return { ok: false, response: problem(401, ErrorCode.TOKEN_EXPIRED, "Sessão expirada.") };
  }
  return { ok: false, response: problem(401, ErrorCode.UNAUTHENTICATED, "Faça login novamente.") };
}
