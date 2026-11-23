"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { OrderTracker } from "./order-tracker";

/** /pedido?token=... : the link in the e-mail. Needs a <Suspense> around it (useSearchParams). */
export function OrderPage() {
  const token = useSearchParams().get("token");

  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold tracking-tight">Seu pedido</h1>
      <OrderTracker token={token} />
      <Link href="/" className="text-sm font-semibold text-muted underline">
        Voltar ao catálogo
      </Link>
    </div>
  );
}
