import { notFound } from "next/navigation";
import { Suspense } from "react";
import { AdminShell } from "@/components/admin/admin-shell";
import { SessionKeeper } from "@/components/admin/session-keeper";
import { readAdminSession } from "@/lib/admin/session";

// Protected pages (/admin/painel, /admin/conta, and Phase 3 screens).
export default function PainelLayout({
  children,
}: {
  children: React.ReactNode;
}) {
  return (
    <SessionKeeper>
      <Suspense>
        <AdminShell>
          <Suspense
            fallback={
              <div
                aria-busy="true"
                className="h-48 rounded-xl border border-line bg-surface"
              />
            }
          >
            <AdminGuard>{children}</AdminGuard>
          </Suspense>
        </AdminShell>
      </Suspense>
    </SessionKeeper>
  );
}

/**
 * Second barrier (proxy.ts is the first): verifies the JWT again on the server. Reads the
 * cookie header the proxy may have rewritten in this same request, so a token renewed by
 * the proxy is accepted here.
 */
async function AdminGuard({ children }: { children: React.ReactNode }) {
  const session = await readAdminSession();
  if (!session) notFound();
  return children;
}
