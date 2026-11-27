import { cookies } from "next/headers";
import { clearSessionCookies, writeSessionCookies } from "@/lib/admin/cookies";
import { ErrorCode, REFRESH_COOKIE } from "@/lib/admin/contract";
import { crossSiteRejection, json, problem } from "@/lib/admin/http";
import { checkAccessToken, isAdmin, timingOf } from "@/lib/admin/jwt";
import { currentClientInfo } from "@/lib/admin/client-info";
import { refreshTokens } from "@/lib/admin/refresh";

/**
 * Proactive refresh (SessionKeeper) and reactive refresh (fetch wrapper after TOKEN_EXPIRED).
 * Goes through the same single-flight as the proxy, so parallel calls share one rotation.
 */
export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const jar = await cookies();
  const refreshToken = jar.get(REFRESH_COOKIE)?.value;
  if (!refreshToken) {
    clearSessionCookies(jar);
    return problem(401, ErrorCode.SESSION_ENDED, "Faça login novamente.");
  }

  const outcome = await refreshTokens(refreshToken, await currentClientInfo());

  if (!outcome.ok) {
    if (outcome.reason === "unavailable") {
      return problem(503, ErrorCode.STORE_UNAVAILABLE, "Serviço indisponível no momento.");
    }
    // REFRESH_REUSE_DETECTED (store revoked the whole family) or invalid/expired refresh
    clearSessionCookies(jar);
    const code = outcome.reason === "reuse" ? ErrorCode.REFRESH_REUSE_DETECTED : ErrorCode.SESSION_ENDED;
    return problem(401, code, "Faça login novamente.");
  }

  const check = await checkAccessToken(outcome.tokens.accessToken);
  if (check.status !== "valid" || !isAdmin(check.claims)) {
    clearSessionCookies(jar);
    return problem(401, ErrorCode.SESSION_ENDED, "Faça login novamente.");
  }

  writeSessionCookies(jar, outcome.tokens);
  return json(timingOf(check.claims));
}
