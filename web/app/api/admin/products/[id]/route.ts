import { adminRoute, isUuid, notFound } from "@/lib/admin/bff";
import { json, noContent, readJson } from "@/lib/admin/http";
import { productBody } from "@/lib/admin/product-body";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminProduct } from "@/lib/admin/types";

type Context = { params: Promise<{ id: string }> };

export async function GET(request: Request, { params }: Context) {
  const { id } = await params;
  return adminRoute(request, async () => {
    if (!isUuid(id)) return notFound();
    return json(await callStoreAsAdmin<AdminProduct>(`/api/admin/products/${id}`));
  });
}

export async function PUT(request: Request, { params }: Context) {
  const { id } = await params;
  return adminRoute(request, async () => {
    if (!isUuid(id)) return notFound();
    const body = productBody(await readJson(request));
    return json(await callStoreAsAdmin<AdminProduct>(`/api/admin/products/${id}`, { method: "PUT", body }));
  });
}

/** Soft delete in store-service. */
export async function DELETE(request: Request, { params }: Context) {
  const { id } = await params;
  return adminRoute(request, async () => {
    if (!isUuid(id)) return notFound();
    await callStoreAsAdmin(`/api/admin/products/${id}`, { method: "DELETE" });
    return noContent();
  });
}
