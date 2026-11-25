import { ORDER_STATUS, PAYMENT_STATUS, type OrderStatus } from "@/lib/admin/types";

const badge = "inline-block rounded-full border px-2 py-0.5 text-xs font-semibold whitespace-nowrap";

export function OrderStatusBadge({ status }: { status: OrderStatus }) {
  const info = ORDER_STATUS[status] ?? { label: status, tone: "border-line text-muted" };
  return <span className={`${badge} ${info.tone}`}>{info.label}</span>;
}

export function paymentStatusLabel(status: string | null): string {
  if (!status) return "—";
  return PAYMENT_STATUS[status] ?? status;
}

export function ProductActiveBadge({ active }: { active: boolean }) {
  return active ? (
    <span className={`${badge} border-ok/30 bg-ok/5 text-ok`}>No catálogo</span>
  ) : (
    <span className={`${badge} border-line bg-background text-muted`}>Fora do catálogo</span>
  );
}
