import Link from "next/link";

// Global 404. Renders inside the root layout only (no store header/cart),
// because unmatched URLs don't belong to any route group.
export default function NotFound() {
  return (
    <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-16 sm:px-6">
      <h1 className="text-2xl font-bold tracking-tight">Página não encontrada</h1>
      <p className="mt-2 text-muted">O endereço que você abriu não existe.</p>
      <Link href="/" className="mt-6 inline-block rounded-lg bg-accent px-4 py-2 text-sm font-semibold text-white hover:brightness-110">
        Voltar para a loja
      </Link>
    </main>
  );
}
