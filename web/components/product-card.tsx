"use client";

import { MAX_QUANTITY_PER_ITEM, type Product } from "@/lib/types";
import { formatBRL } from "@/lib/format";
import { useCart } from "./cart-provider";
import { ProductTile } from "./product-tile";

export function ProductCard({ product }: { product: Product }) {
  const { cart, busy, addItem } = useCart();

  const inCart =
    cart?.status === "ACTIVE"
      ? (cart.items.find((item) => item.productId === product.id)?.quantity ??
        0)
      : 0;
  const atLimit = inCart >= MAX_QUANTITY_PER_ITEM;
  // Older store-service answers have no "available": treat as available
  const outOfStock = product.available === false;

  return (
    // The punched hole and the dashed tear line are a license tag: the card is the thing being sold
    <article className="relative flex flex-col rounded-xl border border-line bg-surface">
      <span
        aria-hidden
        className="absolute left-1/2 top-3 h-2.5 w-2.5 -translate-x-1/2 rounded-full border border-line bg-background"
      />

      <div className="flex flex-1 flex-col gap-3 px-5 pb-5 pt-9">
        <ProductTile
          name={product.name}
          slug={product.slug}
          imageUrl={product.imageUrl}
        />
        <h3 className="text-lg font-semibold leading-snug">{product.name}</h3>
        {product.description && (
          <p className="line-clamp-3 text-sm leading-relaxed text-muted">
            {product.description}
          </p>
        )}
      </div>

      <div className="flex items-center justify-between gap-3 border-t border-dashed border-line px-5 py-4">
        <div>
          <p className="text-xl font-semibold">{formatBRL(product.price)}</p>
          {inCart > 0 && (
            <p className="text-xs text-muted">{inCart} no carrinho</p>
          )}
        </div>

        <button
          type="button"
          onClick={() => void addItem(product.id)}
          disabled={busy || atLimit || outOfStock}
          className="rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white hover:brightness-110 disabled:cursor-not-allowed disabled:opacity-50"
        >
          {outOfStock
            ? "Indisponível"
            : atLimit
              ? "Limite atingido"
              : "Adicionar"}
        </button>
      </div>
    </article>
  );
}
