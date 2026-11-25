import { ErrorCode, STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, noContent, problem, readJson, str, unavailableResponse } from "@/lib/admin/http";
import { callStore } from "@/lib/admin/store-http";

export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const token = str((await readJson(request)).token).trim();
  if (!token) return invalidLink();

  try {
    await callStore(STORE_AUTH.verifyEmail, { method: "POST", body: { token } });
  } catch (error) {
    return unavailableResponse(error) ?? invalidLink();
  }
  return noContent();
}

function invalidLink() {
  return problem(400, ErrorCode.INVALID_TOKEN, "Este link é inválido ou expirou. Peça um novo e-mail de verificação.");
}
