"use client";

import Link from "next/link";
import { orderTokenStore, useStoredValue } from "@/lib/storage";
import { OrderTracker } from "./order-tracker";

type Variant = "success" | "pending" | "failure";

// Mercado Pago sends the customer back here (back_urls). What it says is NOT proof of payment:
// the real status comes from our API, which is updated by the payment webhook.
const INTRO: Record<Variant, { title: string; text: string }> = {
  success: {
    title: "Estamos confirmando seu pagamento",
    text: "Isso costuma levar poucos segundos.",
  },
  pending: {
    title: "Seu pagamento está pendente",
    text: "Assim que o Mercado Pago confirmar, você recebe a chave da licença por e-mail.",
  },
  failure: {
    title: "O pagamento não foi concluído",
    text: "Nenhum valor foi cobrado. Você pode tentar de novo com o mesmo pedido.",
  },
};

export function CheckoutReturn({ variant }: { variant: Variant }) {
  const token = useStoredValue(orderTokenStore);
  const intro = INTRO[variant];

  return (
    <div className="flex flex-col gap-6">
      <div className="max-w-lg">
        <h1 className="text-2xl font-bold tracking-tight">{intro.title}</h1>
        <p className="mt-1 text-muted">{intro.text}</p>
      </div>

      <OrderTracker token={token} />

      <Link href="/" className="text-sm font-semibold text-muted underline">
        Voltar ao catálogo
      </Link>
    </div>
  );
}
