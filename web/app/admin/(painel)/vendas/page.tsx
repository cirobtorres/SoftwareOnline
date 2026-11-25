import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingBlock } from "@/components/admin/data-states";
import { OrdersTable } from "@/components/admin/orders-table";

export const metadata: Metadata = { title: "Vendas | Admin Software Online" };

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold tracking-tight">Vendas</h1>
      <Suspense fallback={<LoadingBlock label="Carregando vendas" />}>
        <OrdersTable />
      </Suspense>
    </div>
  );
}
