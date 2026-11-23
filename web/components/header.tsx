"use client";

import Link from "next/link";
import { useCart } from "./cart-provider";

export function Header() {
  const { itemCount } = useCart();

  return (
    <header className="border-b border-line bg-surface">
      <div className="mx-auto flex max-w-6xl items-center justify-between px-4 py-3 sm:px-6">
        <Link href="/" className="text-lg font-bold tracking-tight">
          Software Online
        </Link>

        <Link
          href="/carrinho"
          className="inline-flex items-center gap-2 rounded-lg border border-line px-3 py-2 text-sm font-medium hover:bg-background"
        >
          Carrinho
          <span
            aria-live="polite"
            aria-label={`${itemCount} ${itemCount === 1 ? "item" : "itens"} no carrinho`}
            className={`inline-flex min-w-6 items-center justify-center rounded-full px-1.5 text-xs font-semibold ${
              itemCount > 0 ? "bg-accent text-white" : "bg-background text-muted"
            }`}
          >
            {itemCount}
          </span>
        </Link>
      </div>
    </header>
  );
}
