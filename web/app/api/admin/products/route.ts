import { adminRoute, forwardQuery } from "@/lib/admin/bff";
import { json, readJson } from "@/lib/admin/http";
import { productBody } from "@/lib/admin/product-body";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminProduct, Page } from "@/lib/admin/types";

/** ?q=&active=&page=&size= */
export function GET(request: Request) {
  return adminRoute(request, async () => {
    const query = forwardQuery(request, ["q", "active", "page", "size"]);
    return json(await callStoreAsAdmin<Page<AdminProduct>>(`/api/admin/products${query}`));
  });
}

export function POST(request: Request) {
  return adminRoute(request, async () => {
    const body = productBody(await readJson(request));
    return json(await callStoreAsAdmin<AdminProduct>("/api/admin/products", { method: "POST", body }), 201);
  });
}
