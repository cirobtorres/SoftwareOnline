import type { Metadata } from "next";
import { CartView } from "@/components/cart-view";

export const metadata: Metadata = { title: "Carrinho | Software Online" };

export default function CartPage() {
  return (
    <>
      <h1 className="mb-6 text-2xl font-bold tracking-tight">Carrinho</h1>
      <CartView />
    </>
  );
}
