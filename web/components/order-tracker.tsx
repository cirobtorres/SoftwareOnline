"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { ApiError, getOrder } from "@/lib/api";
import { formatBRL, orderRef } from "@/lib/format";
import {
  cartIdStore,
  clearCheckoutSession,
  payerEmailStore,
  useStoredValue,
} from "@/lib/storage";
import type { Order, OrderStatus } from "@/lib/types";
import { CheckoutForm } from "./checkout-form";

const POLL_EVERY_MS = 4000;
const MAX_POLLS = 45; // ~3 minutes; after that we stop asking and tell the customer to wait for the e-mail

type State =
  | { kind: "loading" }
  | { kind: "notfound" }
  | { kind: "ready"; order: Order; gaveUp: boolean };

const COPY: Record<OrderStatus, { title: string; text: string; tone: string }> =
  {
    PENDING_PAYMENT: {
      title: "Aguardando a confirmação do pagamento",
      text: "Alguns meios de pagamento levam mais tempo para confirmar. Esta página atualiza sozinha.",
      tone: "text-warn",
    },
    AWAITING_STOCK: {
      title: "Pagamento confirmado",
      text: "Estamos preparando suas chaves de licença. Assim que estiverem prontas, elas chegam no e-mail informado na compra.",
      tone: "text-ok",
    },
    PAID: {
      title: "Pagamento confirmado",
      text: "Você receberá as chaves de licença no e-mail informado na compra. Se não chegar em alguns minutos, confira a caixa de spam.",
      tone: "text-ok",
    },
    REFUNDED: {
      title: "Pedido estornado",
      text: "O pagamento deste pedido foi estornado ou contestado. O valor volta pela forma de pagamento usada.",
      tone: "text-danger",
    },
  };

/** Shows an order and keeps checking it until the payment is confirmed (the webhook is what updates it). */
export function OrderTracker({ token }: { token: string | null }) {
  const [state, setState] = useState<State>({ kind: "loading" });

  useEffect(() => {
    if (!token) return;
    let active = true;
    let timer: ReturnType<typeof setTimeout> | undefined;
    let polls = 0;

    const check = async () => {
      try {
        const order = await getOrder(token);
        if (!active) return;
        setState({ kind: "ready", order, gaveUp: false });
        if (order.status !== "PENDING_PAYMENT") {
          clearCheckoutSession(); // done: the cart and e-mail are no longer needed
          return;
        }
      } catch (e) {
        if (!active) return;
        if (e instanceof ApiError && e.status === 404) {
          setState({ kind: "notfound" });
          return;
        }
        // Any other error is temporary: keep trying
      }

      polls += 1;
      if (polls >= MAX_POLLS) {
        setState((previous) =>
          previous.kind === "ready" ? { ...previous, gaveUp: true } : previous,
        );
        return;
      }
      timer = setTimeout(check, POLL_EVERY_MS);
    };

    void check();

    return () => {
      active = false;
      if (timer) clearTimeout(timer);
    };
  }, [token]);

  if (!token || state.kind === "notfound") {
    return (
      <div className="max-w-lg rounded-xl border border-line bg-surface p-6">
        <h2 className="text-lg font-semibold">Pedido não encontrado</h2>
        <p className="mt-1 text-sm text-muted">
          Abra o link que enviamos por e-mail ou volte ao catálogo para fazer
          uma nova compra.
        </p>
        <Link
          href="/"
          className="mt-4 inline-block rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white hover:brightness-110"
        >
          Ver produtos
        </Link>
      </div>
    );
  }

  if (state.kind === "loading") {
    return (
      <div
        aria-busy="true"
        aria-label="Carregando pedido"
        className="h-48 max-w-lg rounded-xl border border-line bg-surface motion-safe:animate-pulse"
      />
    );
  }

  const { order, gaveUp } = state;
  const copy = COPY[order.status];

  return (
    <div className="max-w-lg rounded-xl border border-line bg-surface">
      <div className="border-b border-line p-6">
        <p className="text-sm text-muted">
          Pedido #{orderRef(order.publicToken)}
        </p>
        <h2 className={`mt-1 text-xl font-semibold ${copy.tone}`} role="status">
          {copy.title}
        </h2>
        <p className="mt-2 text-sm leading-relaxed text-muted">{copy.text}</p>
        {order.status === "PENDING_PAYMENT" && gaveUp && (
          <p className="mt-2 text-sm text-muted">
            Ainda não recebemos a confirmação. Pode fechar esta página:
            enviaremos um e-mail quando o pagamento for confirmado.
          </p>
        )}
      </div>

      <ul className="divide-y divide-line px-6">
        {order.items.map((item) => (
          <li
            key={item.productId}
            className="flex items-baseline justify-between gap-4 py-3 text-sm"
          >
            <span>
              {item.title} <span className="text-muted">× {item.quantity}</span>
            </span>
            <span className="font-medium">{formatBRL(item.subtotal)}</span>
          </li>
        ))}
      </ul>

      <div className="flex items-baseline justify-between border-t border-line p-6">
        <span className="text-sm text-muted">Total</span>
        <span className="text-xl font-semibold">{formatBRL(order.total)}</span>
      </div>

      {order.status === "PENDING_PAYMENT" && <PayAgain />}
    </div>
  );
}

/** Only shown on the device that started the purchase (it still remembers the cart). */
function PayAgain() {
  const cartId = useStoredValue(cartIdStore);
  const email = useStoredValue(payerEmailStore);
  if (!cartId || !email) return null;

  return (
    <div className="border-t border-line p-6">
      <p className="mb-3 text-sm text-muted">
        Fechou a janela do Mercado Pago sem pagar?
      </p>
      <CheckoutForm cartId={cartId} mode="resume" />
    </div>
  );
}
