import { adminRoute } from "@/lib/admin/bff";
import { json } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { ProductStock } from "@/lib/admin/types";

/** Keys per status of every product (available = what can still be sold). */
export function GET(request: Request) {
  return adminRoute(request, async () => json(await callStoreAsAdmin<ProductStock[]>("/api/admin/license-keys/stock")));
}
