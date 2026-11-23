"use client";

import Link from "next/link";
import { formatBRL } from "@/lib/format";
import { MAX_QUANTITY_PER_ITEM, type CartItem } from "@/lib/types";
import { useCart } from "./cart-provider";
import { CheckoutForm } from "./checkout-form";
import { ProductTile } from "./product-tile";

export function CartView() {
  const { cart, loading, busy, error, clearError, setQuantity, removeItem, startNewCart } = useCart();

  if (loading) {
    return (
      <div aria-busy="true" aria-label="Carregando carrinho" className="h-48 rounded-xl border border-line bg-surface motion-safe:animate-pulse" />
    );
  }

  // The cart was already turned into an order and is waiting for payment
  if (cart?.status === "CHECKED_OUT") {
    return (
      <div className="max-w-lg rounded-xl border border-line bg-surface p-6">
        <h2 className="text-lg font-semibold">Você tem um pedido aguardando pagamento</h2>
        <p className="mt-1 text-sm text-muted">
          Total de {formatBRL(cart.total)} em {cart.itemCount} {cart.itemCount === 1 ? "item" : "itens"}. Termine o
          pagamento ou comece um carrinho novo.
        </p>
        <div className="mt-5">
          <CheckoutForm cartId={cart.id} mode="resume" />
        </div>
        <button type="button" onClick={startNewCart} className="mt-4 text-sm font-semibold text-muted underline">
          Descartar e começar um carrinho novo
        </button>
      </div>
    );
  }

  if (!cart || cart.items.length === 0) {
    return (
      <div className="max-w-lg rounded-xl border border-line bg-surface p-6">
        <h2 className="text-lg font-semibold">Seu carrinho está vazio</h2>
        <p className="mt-1 text-sm text-muted">Escolha uma licença no catálogo para começar.</p>
        <Link href="/" className="mt-4 inline-block rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white hover:brightness-110">
          Ver produtos
        </Link>
      </div>
    );
  }

  return (
    <div className="grid items-start gap-6 lg:grid-cols-[1fr_22rem]">
      <section aria-label="Itens do carrinho" className="rounded-xl border border-line bg-surface">
        {error && (
          <div role="alert" className="flex items-start justify-between gap-4 border-b border-line p-4 text-sm text-danger">
            <p>{error}</p>
            <button type="button" onClick={clearError} className="font-semibold underline">
              Fechar
            </button>
          </div>
        )}
        <ul className="divide-y divide-line">
          {cart.items.map((item) => (
            <CartRow key={item.productId} item={item} busy={busy} onQuantity={setQuantity} onRemove={removeItem} />
          ))}
        </ul>
      </section>

      <aside aria-label="Resumo do pedido" className="rounded-xl border border-line bg-surface p-5">
        <div className="flex items-baseline justify-between">
          <span className="text-sm text-muted">
            Total ({cart.itemCount} {cart.itemCount === 1 ? "item" : "itens"})
          </span>
          <span className="text-2xl font-semibold">{formatBRL(cart.total)}</span>
        </div>
        <p className="mt-1 text-xs text-muted">A chave da licença chega por e-mail assim que o pagamento for confirmado.</p>
        <div className="mt-5">
          <CheckoutForm cartId={cart.id} mode="new" />
        </div>
      </aside>
    </div>
  );
}

function CartRow({
  item,
  busy,
  onQuantity,
  onRemove,
}: {
  item: CartItem;
  busy: boolean;
  onQuantity: (productId: string, quantity: number) => Promise<void>;
  onRemove: (productId: string) => Promise<void>;
}) {
  const stepper = "h-8 w-8 rounded-lg border border-line text-lg leading-none hover:bg-background disabled:cursor-not-allowed disabled:opacity-40";

  return (
    <li className="flex flex-wrap items-center gap-4 p-4">
      <ProductTile name={item.name} slug={item.slug} imageUrl={item.imageUrl} size="sm" />

      <div className="min-w-40 flex-1">
        <p className="font-semibold leading-snug">{item.name}</p>
        <p className="text-sm text-muted">{formatBRL(item.unitPrice)} por licença</p>
      </div>

      <div className="flex items-center gap-2" role="group" aria-label={`Quantidade de ${item.name}`}>
        <button
          type="button"
          className={stepper}
          aria-label="Diminuir quantidade"
          disabled={busy || item.quantity <= 1}
          onClick={() => void onQuantity(item.productId, item.quantity - 1)}
        >
          −
        </button>
        <span className="w-6 text-center text-sm font-semibold" aria-live="polite">
          {item.quantity}
        </span>
        <button
          type="button"
          className={stepper}
          aria-label="Aumentar quantidade"
          disabled={busy || item.quantity >= MAX_QUANTITY_PER_ITEM}
          onClick={() => void onQuantity(item.productId, item.quantity + 1)}
        >
          +
        </button>
      </div>

      <p className="w-24 text-right font-semibold">{formatBRL(item.subtotal)}</p>

      <button
        type="button"
        disabled={busy}
        onClick={() => void onRemove(item.productId)}
        className="text-sm text-muted underline hover:text-danger disabled:opacity-50"
        aria-label={`Remover ${item.name} do carrinho`}
      >
        Remover
      </button>
    </li>
  );
}
