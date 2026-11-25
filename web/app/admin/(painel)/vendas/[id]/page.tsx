import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingBlock } from "@/components/admin/data-states";
import { OrderDetail } from "@/components/admin/order-detail";

export const metadata: Metadata = { title: "Venda | Admin Software Online" };

export default function Page() {
  return (
    <Suspense fallback={<LoadingBlock label="Carregando venda" />}>
      <OrderDetail />
    </Suspense>
  );
}
