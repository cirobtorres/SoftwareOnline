import type { Metadata } from "next";
import { ChangePasswordForm } from "@/components/admin/change-password-form";

export const metadata: Metadata = { title: "Minha conta | Admin Software Online" };

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <h1 className="text-2xl font-bold tracking-tight">Minha conta</h1>
      <section className="rounded-xl border border-line bg-surface p-6">
        <h2 className="mb-4 font-semibold">Trocar senha</h2>
        <ChangePasswordForm />
      </section>
    </div>
  );
}
