import { ErrorCode, STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, noContent, problem, readJson, str, tooManyAttempts, unavailableResponse } from "@/lib/admin/http";
import { callStore } from "@/lib/admin/store-http";

/** Always 204 for any e-mail (does not reveal which accounts exist). */
export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const email = str((await readJson(request)).email).trim();
  if (!email) return problem(400, ErrorCode.INVALID_REQUEST, "Informe o e-mail.");

  try {
    await callStore(STORE_AUTH.forgotPassword, { method: "POST", body: { email } });
  } catch (error) {
    const blocking = tooManyAttempts(error) ?? unavailableResponse(error);
    if (blocking) return blocking;
    // 4xx (unknown e-mail, inactive user...) is answered like success
  }
  return noContent();
}
