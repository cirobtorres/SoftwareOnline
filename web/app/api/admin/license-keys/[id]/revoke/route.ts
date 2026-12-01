import { adminRoute, isUuid, notFound } from "@/lib/admin/bff";
import { json } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminLicenseKey } from "@/lib/admin/types";

type Context = { params: Promise<{ id: string }> };

/** AVAILABLE -> REVOKED. 409 LICENSE_KEY_NOT_REVOCABLE if it was already reserved, delivered or revoked. */
export async function POST(request: Request, { params }: Context) {
  const { id } = await params;
  return adminRoute(request, async () => {
    if (!isUuid(id)) return notFound();
    return json(await callStoreAsAdmin<AdminLicenseKey>(`/api/admin/license-keys/${id}/revoke`, { method: "POST" }));
  });
}
