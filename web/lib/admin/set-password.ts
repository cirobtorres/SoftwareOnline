import { ErrorCode } from "@/lib/admin/contract";
import { crossSiteRejection, noContent, problem, readJson, str, tooManyAttempts, unavailableResponse } from "@/lib/admin/http";
import { passwordError } from "@/lib/admin/password";
import { callStore, StoreError } from "@/lib/admin/store-http";

/**
 * Shared by reset-password and accept-invite: a one-time token from the e-mail + the new password.
 */
export async function setPasswordWithToken(request: Request, storePath: string) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const body = await readJson(request);
  const token = str(body.token).trim();
  const password = str(body.password);

  if (!token) return invalidLink();
  const invalid = passwordError(password);
  if (invalid) return problem(400, ErrorCode.INVALID_PASSWORD, invalid);

  try {
    await callStore(storePath, { method: "POST", body: { token, newPassword: password } });
  } catch (error) {
    const blocking = tooManyAttempts(error) ?? unavailableResponse(error);
    if (blocking) return blocking;
    if (error instanceof StoreError && error.code === "VALIDATION_FAILED") {
      const message = error.errors?.newPassword ?? "A senha não atende à política de segurança.";
      return problem(400, ErrorCode.INVALID_PASSWORD, message);
    }
    return invalidLink();
  }
  return noContent();
}

function invalidLink() {
  return problem(400, ErrorCode.INVALID_TOKEN, "Este link é inválido ou expirou. Peça um novo.");
}
