import { ProductGrid } from "../components/product-grid";

export default function Home() {
  return (
    <>
      <section className="mb-10 max-w-2xl">
        <h1 className="text-3xl font-bold tracking-tight sm:text-4xl">
          Licenças de software, entregues por e-mail.
        </h1>
        <p className="mt-3 text-lg leading-relaxed text-muted">
          Escolha o produto, pague pelo Mercado Pago e receba a chave assim que
          o pagamento for confirmado.
        </p>
      </section>

      <ProductGrid />
    </>
  );
}
