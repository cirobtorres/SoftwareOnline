// Shapes returned by the store-service (see store-service/dto). Prices come as JSON numbers.

export type Product = {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  price: number;
  imageUrl: string | null;
  // false = no license key in stock: it can't be added to the cart (SPEC §8.4)
  available: boolean;
};

export type CartItem = {
  productId: string;
  slug: string;
  name: string;
  imageUrl: string | null;
  unitPrice: number;
  quantity: number;
  subtotal: number;
  // false = product deleted, taken off the catalog or out of license keys: checkout is refused
  available: boolean;
};

export type Cart = {
  id: string;
  // CHECKED_OUT = already turned into an order (waiting for payment); it can't be edited anymore
  status: "ACTIVE" | "CHECKED_OUT";
  itemCount: number;
  total: number;
  items: CartItem[];
};

export type CheckoutResponse = {
  publicToken: string;
  total: number;
  checkoutUrl: string;
};

// AWAITING_STOCK = paid, but the license key is not in stock yet: sent by e-mail as soon as it arrives
export type OrderStatus =
  | "PENDING_PAYMENT"
  | "AWAITING_STOCK"
  | "PAID"
  | "REFUNDED";

export type OrderItem = {
  productId: string;
  title: string;
  quantity: number;
  unitPrice: number;
  subtotal: number;
};

export type Order = {
  publicToken: string;
  status: OrderStatus;
  paymentStatus: string | null;
  total: number;
  createdAt: string;
  paidAt: string | null;
  items: OrderItem[];
};

// Same limit enforced by the store-service (Cart.MAX_QUANTITY_PER_ITEM)
export const MAX_QUANTITY_PER_ITEM = 10;
