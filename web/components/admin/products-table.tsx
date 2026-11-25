"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { adminFetch, AdminApiError } from "@/lib/admin/client";
import type { AdminProduct, Page } from "@/lib/admin/types";
import { useAdminQuery } from "@/lib/admin/use-admin-query";
import { formatBRL } from "@/lib/format";
import { ConfirmDialog } from "./confirm-dialog";
import { EmptyBlock, ErrorBlock, LoadingBlock } from "./data-states";
import { FormSuccess } from "./form-message";
import { Pagination } from "./pagination";
import { ProductActiveBadge } from "./status-badge";
import { inputClass, labelClass, primaryButtonClass, secondaryButtonClass } from "./ui";
import { pageFromUrl, useUrlState } from "./use-url-state";

const PAGE_SIZE = 20;

/** /admin/produtos?busca=&situacao=ativos|inativos&pagina= (needs <Suspense>: useSearchParams). */
export function ProductsTable() {
  const { params, update } = useUrlState();
  const search = params.get("busca") ?? "";
  const situation = params.get("situacao") ?? "";
  const page = pageFromUrl(params);

  const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (search) query.set("q", search);
  if (situation === "ativos") query.set("active", "true");
  if (situation === "inativos") query.set("active", "false");

  const { data, error, loading, reload } = useAdminQuery<Page<AdminProduct>>(`/api/admin/products?${query}`);

  const [toDelete, setToDelete] = useState<AdminProduct | null>(null);
  const [deleting, setDeleting] = useState(false);
  const [deleteError, setDeleteError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function confirmDelete() {
    if (!toDelete) return;
    setDeleting(true);
    setDeleteError(null);
    try {
      await adminFetch(`/api/admin/products/${toDelete.id}`, { method: "DELETE" });
      setNotice(`"${toDelete.name}" foi excluído.`);
      setToDelete(null);
      // Last item of the last page: go back one page
      if (data && data.content.length === 1 && page > 0) update({ pagina: String(page) });
      else reload();
    } catch (e) {
      setDeleteError(e instanceof AdminApiError ? e.message : "Não foi possível excluir. Tente novamente.");
    } finally {
      setDeleting(false);
    }
  }

  const filtered = Boolean(search || situation);

  return (
    <div className="flex flex-col gap-4">
      <Filters
        key={`${search}|${situation}`}
        search={search}
        situation={situation}
        onApply={(next) => update({ busca: next.search || null, situacao: next.situation || null, pagina: null })}
      />

      {notice && <FormSuccess>{notice}</FormSuccess>}

      <section aria-label="Produtos" className="overflow-hidden rounded-xl border border-line bg-surface">
        {loading && <LoadingBlock label="Carregando produtos" />}
        {error && <ErrorBlock error={error} onRetry={reload} />}

        {data && data.content.length === 0 && (
          <EmptyBlock title={filtered ? "Nenhum produto encontrado" : "Nenhum produto cadastrado"}>
            {filtered ? "Ajuste a busca ou os filtros." : "Cadastre o primeiro produto para ele aparecer no catálogo."}
          </EmptyBlock>
        )}

        {data && data.content.length > 0 && (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-line text-xs text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Produto</th>
                    <th scope="col" className="px-4 py-3 font-medium">Preço</th>
                    <th scope="col" className="px-4 py-3 font-medium">Situação</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Ações</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.content.map((product) => (
                    <tr key={product.id}>
                      <td className="px-4 py-3">
                        <p className="font-semibold">{product.name}</p>
                        <p className="text-xs text-muted">{product.slug}</p>
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">{formatBRL(product.price)}</td>
                      <td className="px-4 py-3">
                        <ProductActiveBadge active={product.active} />
                      </td>
                      <td className="px-4 py-3">
                        <div className="flex justify-end gap-2">
                          <Link href={`/admin/produtos/${product.id}/editar`} className={secondaryButtonClass}>
                            Editar
                          </Link>
                          <button
                            type="button"
                            className={`${secondaryButtonClass} text-danger`}
                            onClick={() => {
                              setNotice(null);
                              setDeleteError(null);
                              setToDelete(product);
                            }}
                          >
                            Excluir
                          </button>
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
            <Pagination
              page={data.page}
              totalPages={data.totalPages}
              totalElements={data.totalElements}
              onPage={(next) => update({ pagina: next > 0 ? String(next + 1) : null })}
            />
          </>
        )}
      </section>

      <ConfirmDialog
        open={toDelete !== null}
        title="Excluir produto?"
        confirmLabel="Excluir"
        busy={deleting}
        error={deleteError}
        onConfirm={confirmDelete}
        onCancel={() => setToDelete(null)}
      >
        <p>
          <strong className="text-foreground">{toDelete?.name}</strong> sai do catálogo e da busca. Pedidos já feitos
          continuam com ele, e carrinhos que o têm passam a mostrá-lo como indisponível.
        </p>
      </ConfirmDialog>
    </div>
  );
}

function Filters({
  search,
  situation,
  onApply,
}: {
  search: string;
  situation: string;
  onApply: (filters: { search: string; situation: string }) => void;
}) {
  const [draftSearch, setDraftSearch] = useState(search);
  const [draftSituation, setDraftSituation] = useState(situation);

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    onApply({ search: draftSearch.trim(), situation: draftSituation });
  }

  return (
    <form onSubmit={onSubmit} role="search" className="flex flex-wrap items-end gap-3">
      <div className="min-w-56 flex-1">
        <label htmlFor="product-search" className={labelClass}>
          Buscar
        </label>
        <input
          id="product-search"
          type="search"
          placeholder="Nome ou slug"
          value={draftSearch}
          onChange={(event) => setDraftSearch(event.target.value)}
          className={inputClass}
        />
      </div>
      <div>
        <label htmlFor="product-situation" className={labelClass}>
          Situação
        </label>
        <select
          id="product-situation"
          value={draftSituation}
          onChange={(event) => setDraftSituation(event.target.value)}
          className={inputClass}
        >
          <option value="">Todas</option>
          <option value="ativos">No catálogo</option>
          <option value="inativos">Fora do catálogo</option>
        </select>
      </div>
      <button type="submit" className={primaryButtonClass}>
        Filtrar
      </button>
    </form>
  );
}
