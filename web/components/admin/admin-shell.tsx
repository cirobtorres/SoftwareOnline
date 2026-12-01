"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { adminFetch, AdminApiError, announceSessionEnded, postPublic } from "@/lib/admin/client";
import { ADMIN_LOGIN_PATH, BFF } from "@/lib/admin/contract";
import { useAdminUser } from "./session-keeper";
import { secondaryButtonClass } from "./ui";

const NAV = [
  { href: "/admin/painel", label: "Painel" },
  { href: "/admin/produtos", label: "Produtos" },
  { href: "/admin/vendas", label: "Vendas" },
  { href: "/admin/chaves", label: "Chaves" },
  { href: "/admin/conta", label: "Minha conta" },
];

/** Painel chrome: menu, logged user and the sign-out buttons. */
export function AdminShell({ children }: { children: React.ReactNode }) {
  const pathname = usePathname();
  const user = useAdminUser();
  const [busy, setBusy] = useState<"one" | "all" | null>(null);
  const [error, setError] = useState<string | null>(null);

  async function signOut(scope: "one" | "all") {
    if (scope === "all" && !window.confirm("Encerrar a sessão em todos os dispositivos, inclusive este?")) return;
    setBusy(scope);
    setError(null);
    try {
      if (scope === "all") await adminFetch(BFF.signOutAll, { method: "POST" });
      else await postPublic(BFF.signOut);
      announceSessionEnded(); // the other tabs go to the login too
      window.location.assign(ADMIN_LOGIN_PATH);
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Não foi possível sair. Tente novamente.");
      setBusy(null);
    }
  }

  return (
    <>
      <header className="border-b border-line bg-surface">
        <div className="mx-auto flex max-w-6xl flex-wrap items-center gap-x-6 gap-y-3 px-4 py-3 sm:px-6">
          <Link href="/admin/painel" className="text-lg font-bold tracking-tight">
            Software Online <span className="font-medium text-muted">· Admin</span>
          </Link>

          <nav aria-label="Menu do painel" className="flex gap-1">
            {NAV.map((item) => {
              // Sub-pages (/admin/produtos/novo, /admin/vendas/[id]) keep their section highlighted
              const active = pathname === item.href || pathname.startsWith(`${item.href}/`);
              return (
                <Link
                  key={item.href}
                  href={item.href}
                  aria-current={active ? "page" : undefined}
                  className={`rounded-lg px-3 py-2 text-sm font-medium ${
                    active ? "bg-background text-foreground" : "text-muted hover:text-foreground"
                  }`}
                >
                  {item.label}
                </Link>
              );
            })}
          </nav>

          <div className="ml-auto flex flex-wrap items-center gap-2">
            {user && <span className="text-sm text-muted">{user.name ?? user.email ?? "Administrador"}</span>}
            <button type="button" onClick={() => signOut("one")} disabled={busy !== null} className={secondaryButtonClass}>
              {busy === "one" ? "Saindo…" : "Sair"}
            </button>
            <button type="button" onClick={() => signOut("all")} disabled={busy !== null} className={secondaryButtonClass}>
              {busy === "all" ? "Saindo…" : "Sair de todos os dispositivos"}
            </button>
          </div>
        </div>
        {error && (
          <p role="alert" className="mx-auto max-w-6xl px-4 pb-3 text-sm text-danger sm:px-6">
            {error}
          </p>
        )}
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6">{children}</main>
    </>
  );
}
