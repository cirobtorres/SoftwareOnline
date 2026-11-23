import type { Metadata } from "next";
import { CheckoutReturn } from "@/components/checkout-return";

export const metadata: Metadata = { title: "Pagamento não concluído | Software Online" };

// Mercado Pago sends the customer back to this page after the payment screen
export default function Page() {
  return <CheckoutReturn variant="failure" />;
}
