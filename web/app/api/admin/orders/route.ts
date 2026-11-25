import { adminRoute, forwardQuery } from "@/lib/admin/bff";
import { json } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminOrderSummary, Page } from "@/lib/admin/types";

/** ?status=&from=AAAA-MM-DD&to=AAAA-MM-DD&page=&size= (newest first). */
export function GET(request: Request) {
  return adminRoute(request, async () => {
    const query = forwardQuery(request, ["status", "from", "to", "page", "size"]);
    return json(await callStoreAsAdmin<Page<AdminOrderSummary>>(`/api/admin/orders${query}`));
  });
}
