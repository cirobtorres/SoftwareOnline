"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import type { AdminProduct } from "@/lib/admin/types";
import { useAdminQuery } from "@/lib/admin/use-admin-query";
import { EmptyBlock, ErrorBlock, LoadingBlock } from "./data-states";
import { ProductForm } from "./product-form";
import { linkClass } from "./ui";

/** /admin/produtos/[id]/editar: loads the product, then the form. */
export function ProductEditor() {
  const { id } = useParams<{ id: string }>();
  const { data, error, loading, reload } = useAdminQuery<AdminProduct>(`/api/admin/products/${id}`);

  if (data) return <ProductForm key={data.id} product={data} />;

  return (
    <div className="max-w-2xl rounded-xl border border-line bg-surface">
      {loading && <LoadingBlock label="Carregando produto" rows={5} />}
      {error &&
        (error.status === 404 ? (
          <EmptyBlock title="Produto não encontrado">
            Ele pode ter sido excluído.{" "}
            <Link href="/admin/produtos" className={linkClass}>
              Voltar para produtos
            </Link>
          </EmptyBlock>
        ) : (
          <ErrorBlock error={error} onRetry={reload} />
        ))}
    </div>
  );
}
