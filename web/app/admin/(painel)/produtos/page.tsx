import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { LoadingBlock } from "@/components/admin/data-states";
import { ProductsTable } from "@/components/admin/products-table";
import { primaryButtonClass } from "@/components/admin/ui";

export const metadata: Metadata = { title: "Produtos | Admin Software Online" };

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <h1 className="text-2xl font-bold tracking-tight">Produtos</h1>
        <Link href="/admin/produtos/novo" className={primaryButtonClass}>
          Novo produto
        </Link>
      </div>
      {/* useSearchParams (filters in the URL) needs a Suspense boundary */}
      <Suspense fallback={<LoadingBlock label="Carregando produtos" />}>
        <ProductsTable />
      </Suspense>
    </div>
  );
}
