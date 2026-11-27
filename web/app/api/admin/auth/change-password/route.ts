import { cookies } from "next/headers";
import { clearSessionCookies, writeSessionCookies } from "@/lib/admin/cookies";
import { ErrorCode, STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, noContent, problem, readJson, str, tooManyAttempts, unavailableResponse } from "@/lib/admin/http";
import { passwordError } from "@/lib/admin/password";
import { requireAdmin } from "@/lib/admin/session";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import { isTokenPair, StoreError } from "@/lib/admin/store-http";

export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const auth = await requireAdmin();
  if (!auth.ok) return auth.response;

  const body = await readJson(request);
  const currentPassword = str(body.currentPassword);
  const newPassword = str(body.newPassword);

  if (!currentPassword) return problem(400, ErrorCode.INVALID_REQUEST, "Informe a senha atual.");
  const invalid = passwordError(newPassword);
  if (invalid) return problem(400, ErrorCode.INVALID_PASSWORD, invalid);
  if (newPassword === currentPassword) {
    return problem(400, ErrorCode.INVALID_PASSWORD, "A nova senha precisa ser diferente da atual.");
  }

  let result: unknown;
  try {
    result = await callStoreAsAdmin<unknown>(STORE_AUTH.changePassword, {
      method: "POST",
      body: { currentPassword, newPassword },
    });
  } catch (error) {
    const blocking = tooManyAttempts(error) ?? unavailableResponse(error);
    if (blocking) return blocking;
    if (error instanceof StoreError) {
      if (error.code === ErrorCode.INVALID_CURRENT_PASSWORD || error.status === 403) {
        return problem(400, ErrorCode.INVALID_CURRENT_PASSWORD, "A senha atual não confere.");
      }
      if (error.code === ErrorCode.VALIDATION_FAILED) {
        return problem(400, ErrorCode.INVALID_PASSWORD, error.errors?.newPassword ?? "A nova senha não atende à política de segurança.");
      }
      if (error.status === 401) {
        clearSessionCookies(await cookies());
        return problem(401, ErrorCode.SESSION_ENDED, "Faça login novamente.");
      }
    }
    return problem(400, ErrorCode.INVALID_PASSWORD, "Não foi possível trocar a senha. Confira os dados.");
  }

  // SPEC §6.5: the store revokes every session and returns a new pair for this one
  if (isTokenPair(result)) writeSessionCookies(await cookies(), result);
  return noContent();
}
