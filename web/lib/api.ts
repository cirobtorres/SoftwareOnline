import type { Cart, CheckoutResponse, Order, Product } from "./types";

export const API_URL = (
  process.env.NEXT_PUBLIC_API_URL ?? "http://localhost:8080"
).replace(/\/$/, "");

// Titles the store-service uses when the cart id we hold is no longer usable
export const CART_NOT_FOUND = "Carrinho não encontrado";
export const CART_ALREADY_CLOSED = "Carrinho já finalizado";

/** Error answered by the API (RFC 9457 "problem detail") or a network failure (status 0). */
export class ApiError extends Error {
  readonly status: number;
  readonly title: string;

  constructor(status: number, title: string, detail: string) {
    super(detail);
    this.name = "ApiError";
    this.status = status;
    this.title = title;
  }
}

type Problem = { title?: string; detail?: string };

async function request<T>(
  path: string,
  init: { method?: string; body?: unknown } = {},
): Promise<T> {
  const hasBody = init.body !== undefined;
  let response: Response;

  try {
    response = await fetch(`${API_URL}${path}`, {
      method: init.method ?? "GET",
      // Content-Type only when there is a body: a GET with it would trigger a CORS preflight for nothing
      headers: hasBody ? { "Content-Type": "application/json" } : undefined,
      body: hasBody ? JSON.stringify(init.body) : undefined,
      cache: "no-store",
    });
  } catch {
    throw new ApiError(
      0,
      "Sem conexão",
      "Não foi possível falar com a loja. Tente novamente em instantes.",
    );
  }

  if (!response.ok) {
    const problem = (await response.json().catch(() => null)) as Problem | null;
    throw new ApiError(
      response.status,
      problem?.title ?? "Erro",
      problem?.detail ?? `A loja respondeu com erro ${response.status}.`,
    );
  }

  return (await response.json()) as T;
}

export const getProducts = () => request<Product[]>("/api/products");

export const createCart = () => request<Cart>("/api/carts", { method: "POST" });

export const getCart = (cartId: string) =>
  request<Cart>(`/api/carts/${cartId}`);

export const addCartItem = (
  cartId: string,
  productId: string,
  quantity: number,
) =>
  request<Cart>(`/api/carts/${cartId}/items`, {
    method: "POST",
    body: { productId, quantity },
  });

export const setCartItemQuantity = (
  cartId: string,
  productId: string,
  quantity: number,
) =>
  request<Cart>(`/api/carts/${cartId}/items/${productId}`, {
    method: "PUT",
    body: { quantity },
  });

export const removeCartItem = (cartId: string, productId: string) =>
  request<Cart>(`/api/carts/${cartId}/items/${productId}`, {
    method: "DELETE",
  });

export const checkout = (cartId: string, payerEmail: string) =>
  request<CheckoutResponse>("/api/checkout", {
    method: "POST",
    body: { cartId, payerEmail },
  });

export const getOrder = (publicToken: string) =>
  request<Order>(`/api/orders/${publicToken}`);

/** A message that is safe to show to the customer. */
export function messageOf(error: unknown): string {
  return error instanceof ApiError
    ? error.message
    : "Algo deu errado. Tente novamente.";
}
