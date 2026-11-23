import type { Metadata } from "next";
import { Suspense } from "react";
import { OrderPage } from "@/components/order-page";

export const metadata: Metadata = { title: "Seu pedido | Software Online" };

export default function Page() {
  // useSearchParams (inside OrderPage) needs a Suspense boundary
  return (
    <Suspense fallback={<div aria-busy="true" className="h-48 max-w-lg rounded-xl border border-line bg-surface" />}>
      <OrderPage />
    </Suspense>
  );
}
