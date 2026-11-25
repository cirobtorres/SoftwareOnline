// Shapes returned by the store-service (see store-service/dto). Prices come as JSON numbers.

export type Product = {
  id: string;
  slug: string;
  name: string;
  description: string | null;
  price: number;
  imageUrl: string | null;
};

export type CartItem = {
  productId: string;
  slug: string;
  name: string;
  imageUrl: string | null;
  unitPrice: number;
  quantity: number;
  subtotal: number;
  // false = product deleted or taken off the catalog after it entered the cart: checkout is refused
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

export type OrderStatus = "PENDING_PAYMENT" | "PAID" | "REFUNDED";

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
