// Shapes of the admin BFF (/api/admin/**), same as store-service dto/admin.

export type Page<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type AdminProduct = {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  price: number;
  imageUrl: string | null;
  active: boolean;
  createdAt: string;
  updatedAt: string;
};

export type ProductInput = {
  slug: string;
  name: string;
  description: string | null;
  price: number;
  imageUrl: string | null;
};

export type OrderStatus = "PENDING_PAYMENT" | "PAID" | "REFUNDED";

export const ORDER_STATUS: Record<OrderStatus, { label: string; tone: string }> = {
  PENDING_PAYMENT: { label: "Aguardando pagamento", tone: "border-warn/30 bg-warn/5 text-warn" },
  PAID: { label: "Pago", tone: "border-ok/30 bg-ok/5 text-ok" },
  REFUNDED: { label: "Estornado", tone: "border-line bg-background text-muted" },
};

/** Last status reported by payment-service (Mercado Pago). Unknown values are shown as they come. */
export const PAYMENT_STATUS: Record<string, string> = {
  PENDING: "Pendente",
  IN_PROCESS: "Em análise",
  APPROVED: "Aprovado",
  REJECTED: "Recusado",
  CANCELLED: "Cancelado",
  REFUNDED: "Estornado",
  CHARGED_BACK: "Contestado",
};

export type AdminOrderSummary = {
  id: string;
  reference: string;
  status: OrderStatus;
  paymentStatus: string | null;
  total: number;
  payerEmail: string;
  createdAt: string;
  paidAt: string | null;
};

export type AdminOrderDetail = {
  id: string;
  reference: string;
  status: OrderStatus;
  paymentStatus: string | null;
  total: number;
  createdAt: string;
  paidAt: string | null;
  updatedAt: string;
  buyer: { email: string };
  items: {
    productId: string;
    title: string;
    unitPrice: number;
    quantity: number;
    subtotal: number;
  }[];
};
