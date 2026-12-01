import { adminRoute, forwardQuery, isUuid } from "@/lib/admin/bff";
import { json, problem } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminLicenseKey, Page } from "@/lib/admin/types";

/** ?productId=&status=&page=&size= — keys MASKED by store-service (the full key never reaches the browser). */
export function GET(request: Request) {
  return adminRoute(request, async () => {
    const productId = new URL(request.url).searchParams.get("productId") ?? "";
    if (!isUuid(productId)) return problem(400, "INVALID_REQUEST", "Escolha um produto.", "Dados inválidos");
    const query = forwardQuery(request, ["productId", "status", "page", "size"]);
    return json(await callStoreAsAdmin<Page<AdminLicenseKey>>(`/api/admin/license-keys${query}`));
  });
}
