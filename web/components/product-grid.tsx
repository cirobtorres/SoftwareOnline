"use client";

import { useEffect, useState } from "react";
import { getProducts, messageOf } from "@/lib/api";
import type { Product } from "@/lib/types";
import { useCart } from "./cart-provider";
import { ProductCard } from "./product-card";

type State =
  | { status: "loading" }
  | { status: "error"; message: string }
  | { status: "ready"; products: Product[] };

export function ProductGrid() {
  const [state, setState] = useState<State>({ status: "loading" });
  const [attempt, setAttempt] = useState(0);
  const { error: cartError, clearError } = useCart();

  useEffect(() => {
    let active = true;

    getProducts()
      .then((products) => {
        if (active) setState({ status: "ready", products });
      })
      .catch((e: unknown) => {
        if (active) setState({ status: "error", message: messageOf(e) });
      });

    return () => {
      active = false;
    };
  }, [attempt]);

  function retry() {
    setState({ status: "loading" });
    setAttempt((value) => value + 1);
  }

  if (state.status === "loading") {
    return (
      <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3" aria-busy="true" aria-label="Carregando produtos">
        {[0, 1, 2].map((index) => (
          <div key={index} className="h-64 rounded-xl border border-line bg-surface motion-safe:animate-pulse" />
        ))}
      </div>
    );
  }

  if (state.status === "error") {
    return (
      <div role="alert" className="rounded-xl border border-line bg-surface p-6">
        <p className="font-semibold">Não foi possível carregar os produtos</p>
        <p className="mt-1 text-sm text-muted">{state.message}</p>
        <button
          type="button"
          onClick={retry}
          className="mt-4 rounded-lg border border-line px-4 py-2 text-sm font-semibold hover:bg-background"
        >
          Tentar de novo
        </button>
      </div>
    );
  }

  if (state.products.length === 0) {
    return (
      <div className="rounded-xl border border-line bg-surface p-6">
        <p className="font-semibold">Nenhum produto disponível no momento</p>
        <p className="mt-1 text-sm text-muted">Volte em breve: estamos reabastecendo o catálogo.</p>
      </div>
    );
  }

  return (
    <>
      {cartError && (
        <div
          role="alert"
          className="mb-5 flex items-start justify-between gap-4 rounded-xl border border-danger/30 bg-danger/5 p-4 text-sm text-danger"
        >
          <p>{cartError}</p>
          <button type="button" onClick={clearError} className="font-semibold underline">
            Fechar
          </button>
        </div>
      )}
      <div className="grid gap-5 sm:grid-cols-2 lg:grid-cols-3">
        {state.products.map((product) => (
          <ProductCard key={product.id} product={product} />
        ))}
      </div>
    </>
  );
}
