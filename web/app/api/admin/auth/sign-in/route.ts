import { cookies } from "next/headers";
import { writeSessionCookies } from "@/lib/admin/cookies";
import { ErrorCode, STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, json, problem, readJson, str, tooManyAttempts, unavailableResponse } from "@/lib/admin/http";
import { checkAccessToken, isAdmin, timingOf } from "@/lib/admin/jwt";
import { callStore, isTokenPair } from "@/lib/admin/store-http";

// Same message for every credential problem (wrong password, unknown e-mail, not admin,
// blocked, e-mail not verified...): never tell which one it was.
const GENERIC = "E-mail ou senha inválidos.";

export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const body = await readJson(request);
  const email = str(body.email).trim();
  const password = str(body.password);
  if (!email || !password) return problem(400, ErrorCode.INVALID_CREDENTIALS, GENERIC);

  let tokens: unknown;
  try {
    tokens = await callStore<unknown>(STORE_AUTH.login, { method: "POST", body: { email, password } });
  } catch (error) {
    return tooManyAttempts(error) ?? unavailableResponse(error) ?? problem(401, ErrorCode.INVALID_CREDENTIALS, GENERIC);
  }

  if (!isTokenPair(tokens)) return problem(503, ErrorCode.STORE_UNAVAILABLE, "Serviço indisponível no momento.");

  const check = await checkAccessToken(tokens.accessToken);
  if (check.status !== "valid" || !isAdmin(check.claims)) {
    // Not an admin (or a token we cannot verify): discard the session it got
    await callStore(STORE_AUTH.logout, { method: "POST", body: { refreshToken: tokens.refreshToken } }).catch(() => {});
    return problem(401, ErrorCode.INVALID_CREDENTIALS, GENERIC);
  }

  writeSessionCookies(await cookies(), tokens);
  return json(timingOf(check.claims));
}
