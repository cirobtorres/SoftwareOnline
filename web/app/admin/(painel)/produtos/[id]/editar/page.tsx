import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingBlock } from "@/components/admin/data-states";
import { ProductEditor } from "@/components/admin/product-editor";

export const metadata: Metadata = { title: "Editar produto | Admin Software Online" };

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold tracking-tight">Editar produto</h1>
      <Suspense fallback={<LoadingBlock label="Carregando produto" />}>
        <ProductEditor />
      </Suspense>
    </div>
  );
}
