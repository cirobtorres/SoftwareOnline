"use client";

import Link from "next/link";
import { useParams } from "next/navigation";
import { formatDateTime } from "@/lib/admin/format";
import type { AdminOrderDetail } from "@/lib/admin/types";
import { useAdminQuery } from "@/lib/admin/use-admin-query";
import { formatBRL } from "@/lib/format";
import { EmptyBlock, ErrorBlock, LoadingBlock } from "./data-states";
import { OrderStatusBadge, paymentStatusLabel } from "./status-badge";
import { linkClass } from "./ui";

/** /admin/vendas/[id] */
export function OrderDetail() {
  const { id } = useParams<{ id: string }>();
  const { data: order, error, loading, reload } = useAdminQuery<AdminOrderDetail>(`/api/admin/orders/${id}`);

  return (
    <div className="flex flex-col gap-6">
      <Link href="/admin/vendas" className={linkClass}>
        ← Voltar para vendas
      </Link>

      {loading && (
        <div className="rounded-xl border border-line bg-surface">
          <LoadingBlock label="Carregando venda" rows={4} />
        </div>
      )}

      {error && (
        <div className="rounded-xl border border-line bg-surface">
          {error.status === 404 ? (
            <EmptyBlock title="Venda não encontrada">Confira o link ou volte para a lista.</EmptyBlock>
          ) : (
            <ErrorBlock error={error} onRetry={reload} />
          )}
        </div>
      )}

      {order && (
        <>
          <div className="flex flex-wrap items-center gap-3">
            <h1 className="text-2xl font-bold tracking-tight">
              Pedido <span className="font-mono">{order.reference}</span>
            </h1>
            <OrderStatusBadge status={order.status} />
          </div>

          <section className="grid gap-4 rounded-xl border border-line bg-surface p-5 sm:grid-cols-2 lg:grid-cols-3">
            <Info label="Total" value={formatBRL(order.total)} strong />
            <Info label="Pagamento" value={paymentStatusLabel(order.paymentStatus)} />
            <Info label="Comprador" value={order.buyer.email} />
            <Info label="Criado em" value={formatDateTime(order.createdAt)} />
            <Info label="Pago em" value={formatDateTime(order.paidAt)} />
            <Info label="Última atualização" value={formatDateTime(order.updatedAt)} />
          </section>

          <section aria-label="Itens" className="overflow-hidden rounded-xl border border-line bg-surface">
            <h2 className="border-b border-line px-4 py-3 font-semibold">Itens</h2>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-line text-xs text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Produto</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Preço unitário</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Qtd.</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Subtotal</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {order.items.map((item) => (
                    <tr key={item.productId}>
                      <td className="px-4 py-3 font-semibold">{item.title}</td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">{formatBRL(item.unitPrice)}</td>
                      <td className="px-4 py-3 text-right">{item.quantity}</td>
                      <td className="px-4 py-3 text-right whitespace-nowrap">{formatBRL(item.subtotal)}</td>
                    </tr>
                  ))}
                </tbody>
                <tfoot className="border-t border-line">
                  <tr>
                    <td colSpan={3} className="px-4 py-3 text-right font-semibold">
                      Total
                    </td>
                    <td className="px-4 py-3 text-right font-semibold whitespace-nowrap">{formatBRL(order.total)}</td>
                  </tr>
                </tfoot>
              </table>
            </div>
            <p className="border-t border-line px-4 py-3 text-xs text-muted">
              Nome e preço de cada item são os do momento da compra.
            </p>
          </section>
        </>
      )}
    </div>
  );
}

function Info({ label, value, strong = false }: { label: string; value: string; strong?: boolean }) {
  return (
    <div>
      <p className="text-xs text-muted">{label}</p>
      <p className={`mt-0.5 break-words ${strong ? "text-lg font-semibold" : ""}`}>{value}</p>
    </div>
  );
}
