import type { Metadata } from "next";
import Link from "next/link";

export const metadata: Metadata = { title: "Painel | Admin Software Online" };

const SECTIONS = [
  { href: "/admin/produtos", title: "Produtos", text: "Cadastre, edite e exclua produtos do catálogo." },
  { href: "/admin/vendas", title: "Vendas", text: "Consulte pedidos por status e período." },
];

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold tracking-tight">Painel</h1>
      <div className="grid gap-4 sm:grid-cols-3">
        {SECTIONS.map((section) => (
          <Link
            key={section.href}
            href={section.href}
            className="rounded-xl border border-line bg-surface p-5 hover:border-accent"
          >
            <h2 className="font-semibold">{section.title}</h2>
            <p className="mt-1 text-sm text-muted">{section.text}</p>
          </Link>
        ))}
        <section className="rounded-xl border border-line bg-surface p-5">
          <h2 className="font-semibold">Chaves de licença</h2>
          <p className="mt-1 text-sm text-muted">Em breve.</p>
        </section>
      </div>
    </div>
  );
}
