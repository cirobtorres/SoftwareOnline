import { CartProvider } from "@/components/cart-provider";
import { Header } from "@/components/header";

// Store chrome shared by the public pages: cart state, header and footer.
export default function PublicLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <CartProvider>
      <Header />
      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6">
        {children}
      </main>
      <footer className="border-t border-line px-4 py-6 text-center text-sm text-muted">
        Pagamento processado pelo Mercado Pago.
      </footer>
    </CartProvider>
  );
}
