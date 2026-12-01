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

export type OrderStatus =
  | "PENDING_PAYMENT"
  | "AWAITING_STOCK"
  | "PAID"
  | "REFUNDED";

export const ORDER_STATUS: Record<
  OrderStatus,
  { label: string; tone: string }
> = {
  PENDING_PAYMENT: {
    label: "Aguardando pagamento",
    tone: "border-warn/30 bg-warn/5 text-warn",
  },
  AWAITING_STOCK: {
    label: "Pago, sem chave",
    tone: "border-danger/30 bg-danger/5 text-danger",
  },
  PAID: { label: "Pago", tone: "border-ok/30 bg-ok/5 text-ok" },
  REFUNDED: {
    label: "Estornado",
    tone: "border-line bg-background text-muted",
  },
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

// ---------------------------------------------------------------- license keys (SPEC §8.4)

export type LicenseKeyStatus =
  | "AVAILABLE"
  | "RESERVED"
  | "DELIVERED"
  | "REVOKED";

export const LICENSE_KEY_STATUS: Record<
  LicenseKeyStatus,
  { label: string; tone: string }
> = {
  AVAILABLE: { label: "Disponível", tone: "border-ok/30 bg-ok/5 text-ok" },
  RESERVED: { label: "Reservada", tone: "border-warn/30 bg-warn/5 text-warn" },
  DELIVERED: {
    label: "Entregue",
    tone: "border-accent/30 bg-accent/5 text-accent",
  },
  REVOKED: { label: "Revogada", tone: "border-line bg-background text-muted" },
};

/** Never the full key: only "••••" + the last 4 characters. */
export type AdminLicenseKey = {
  id: string;
  productId: string;
  maskedKey: string;
  status: LicenseKeyStatus;
  orderId: string | null;
  orderReference: string | null;
  createdAt: string;
  reservedAt: string | null;
  deliveredAt: string | null;
  revokedAt: string | null;
};

export type ProductStock = {
  productId: string;
  productName: string;
  productActive: boolean;
  available: number;
  reserved: number;
  delivered: number;
  revoked: number;
};

export type LicenseKeyImportResult = {
  imported: number;
  duplicates: number;
  invalid: number;
  duplicateLines: number[];
  invalidLines: number[];
  ordersFulfilled: number;
};
