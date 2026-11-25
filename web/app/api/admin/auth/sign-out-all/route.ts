import { cookies } from "next/headers";
import { clearSessionCookies } from "@/lib/admin/cookies";
import { STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, noContent, problem, unavailableResponse } from "@/lib/admin/http";
import { requireAdmin } from "@/lib/admin/session";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import { StoreError } from "@/lib/admin/store-http";

/** Revokes every refresh token of the user (all devices), then clears this browser's cookies. */
export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const auth = await requireAdmin();
  if (!auth.ok) return auth.response;

  try {
    await callStoreAsAdmin(STORE_AUTH.logoutAll, { method: "POST" });
  } catch (error) {
    if (error instanceof StoreError && error.status === 401) {
      clearSessionCookies(await cookies());
      return problem(401, error.code ?? "SESSION_ENDED", "Faça login novamente.");
    }
    return unavailableResponse(error) ?? problem(500, "INTERNAL", "Não foi possível encerrar as sessões.");
  }

  clearSessionCookies(await cookies());
  return noContent();
}
