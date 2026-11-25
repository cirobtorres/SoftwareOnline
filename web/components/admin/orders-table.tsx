"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { formatDateTime } from "@/lib/admin/format";
import { ORDER_STATUS, type AdminOrderSummary, type OrderStatus, type Page } from "@/lib/admin/types";
import { useAdminQuery } from "@/lib/admin/use-admin-query";
import { formatBRL } from "@/lib/format";
import { EmptyBlock, ErrorBlock, LoadingBlock } from "./data-states";
import { FormError } from "./form-message";
import { Pagination } from "./pagination";
import { OrderStatusBadge, paymentStatusLabel } from "./status-badge";
import { inputClass, labelClass, linkClass, primaryButtonClass } from "./ui";
import { pageFromUrl, useUrlState } from "./use-url-state";

const PAGE_SIZE = 20;
const DATE = /^\d{4}-\d{2}-\d{2}$/;
const STATUSES = Object.keys(ORDER_STATUS) as OrderStatus[];

/** /admin/vendas?status=&de=AAAA-MM-DD&ate=AAAA-MM-DD&pagina= (needs <Suspense>: useSearchParams). */
export function OrdersTable() {
  const { params, update } = useUrlState();
  const rawStatus = params.get("status") ?? "";
  const status = STATUSES.includes(rawStatus as OrderStatus) ? rawStatus : "";
  const from = DATE.test(params.get("de") ?? "") ? params.get("de")! : "";
  const to = DATE.test(params.get("ate") ?? "") ? params.get("ate")! : "";
  const page = pageFromUrl(params);
  const invertedPeriod = Boolean(from && to && from > to);

  const query = new URLSearchParams({ page: String(page), size: String(PAGE_SIZE) });
  if (status) query.set("status", status);
  if (from) query.set("from", from);
  if (to) query.set("to", to);

  const { data, error, loading, reload } = useAdminQuery<Page<AdminOrderSummary>>(
    invertedPeriod ? null : `/api/admin/orders?${query}`,
  );
  const filtered = Boolean(status || from || to);

  return (
    <div className="flex flex-col gap-4">
      <Filters
        key={`${status}|${from}|${to}`}
        status={status}
        from={from}
        to={to}
        onApply={(next) => update({ status: next.status || null, de: next.from || null, ate: next.to || null, pagina: null })}
      />

      <section aria-label="Vendas" className="overflow-hidden rounded-xl border border-line bg-surface">
        {invertedPeriod && <EmptyBlock title="Período inválido">A data inicial é depois da data final.</EmptyBlock>}
        {loading && <LoadingBlock label="Carregando vendas" />}
        {error && <ErrorBlock error={error} onRetry={reload} />}

        {data && data.content.length === 0 && (
          <EmptyBlock title={filtered ? "Nenhuma venda encontrada" : "Nenhuma venda ainda"}>
            {filtered ? (
              <button type="button" className={linkClass} onClick={() => update({ status: null, de: null, ate: null, pagina: null })}>
                Limpar filtros
              </button>
            ) : (
              "As vendas aparecem aqui assim que o primeiro pedido for feito."
            )}
          </EmptyBlock>
        )}

        {data && data.content.length > 0 && (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-line text-xs text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Pedido</th>
                    <th scope="col" className="px-4 py-3 font-medium">Data</th>
                    <th scope="col" className="px-4 py-3 font-medium">Comprador</th>
                    <th scope="col" className="px-4 py-3 font-medium">Status</th>
                    <th scope="col" className="px-4 py-3 font-medium">Pagamento</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Total</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.content.map((order) => (
                    <tr key={order.id} className="hover:bg-background">
                      <td className="px-4 py-3">
                        <Link href={`/admin/vendas/${order.id}`} className="font-mono font-semibold underline">
                          {order.reference}
                        </Link>
                      </td>
                      <td className="px-4 py-3 whitespace-nowrap">{formatDateTime(order.createdAt)}</td>
                      <td className="max-w-56 truncate px-4 py-3" title={order.payerEmail}>
                        {order.payerEmail}
                      </td>
                      <td className="px-4 py-3">
                        <OrderStatusBadge status={order.status} />
                      </td>
                      <td className="px-4 py-3 text-muted">{paymentStatusLabel(order.paymentStatus)}</td>
                      <td className="px-4 py-3 text-right font-semibold whitespace-nowrap">{formatBRL(order.total)}</td>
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
    </div>
  );
}

function Filters({
  status,
  from,
  to,
  onApply,
}: {
  status: string;
  from: string;
  to: string;
  onApply: (filters: { status: string; from: string; to: string }) => void;
}) {
  const [draft, setDraft] = useState({ status, from, to });
  const [error, setError] = useState<string | null>(null);

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (draft.from && draft.to && draft.from > draft.to) {
      setError("A data inicial não pode ser depois da data final.");
      return;
    }
    setError(null);
    onApply(draft);
  }

  return (
    <form onSubmit={onSubmit} role="search" className="flex flex-col gap-2">
      <div className="flex flex-wrap items-end gap-3">
        <div>
          <label htmlFor="order-status" className={labelClass}>
            Status
          </label>
          <select
            id="order-status"
            value={draft.status}
            onChange={(event) => setDraft({ ...draft, status: event.target.value })}
            className={inputClass}
          >
            <option value="">Todos</option>
            {STATUSES.map((value) => (
              <option key={value} value={value}>
                {ORDER_STATUS[value].label}
              </option>
            ))}
          </select>
        </div>
        <div>
          <label htmlFor="order-from" className={labelClass}>
            De
          </label>
          <input
            id="order-from"
            type="date"
            value={draft.from}
            max={draft.to || undefined}
            onChange={(event) => setDraft({ ...draft, from: event.target.value })}
            className={inputClass}
          />
        </div>
        <div>
          <label htmlFor="order-to" className={labelClass}>
            Até
          </label>
          <input
            id="order-to"
            type="date"
            value={draft.to}
            min={draft.from || undefined}
            onChange={(event) => setDraft({ ...draft, to: event.target.value })}
            className={inputClass}
          />
        </div>
        <button type="submit" className={primaryButtonClass}>
          Filtrar
        </button>
      </div>
      <FormError message={error} />
    </form>
  );
}
