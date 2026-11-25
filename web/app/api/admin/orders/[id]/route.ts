import { adminRoute, isUuid, notFound } from "@/lib/admin/bff";
import { json } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { AdminOrderDetail } from "@/lib/admin/types";

export async function GET(request: Request, { params }: { params: Promise<{ id: string }> }) {
  const { id } = await params;
  return adminRoute(request, async () => {
    if (!isUuid(id)) return notFound();
    return json(await callStoreAsAdmin<AdminOrderDetail>(`/api/admin/orders/${id}`));
  });
}
