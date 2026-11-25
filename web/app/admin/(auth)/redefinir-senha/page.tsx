import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/admin/reset-password-form";

export const metadata: Metadata = { title: "Redefinir senha | Admin Software Online" };

// Also the invite page: ?token=...&tipo=convite
export default function Page() {
  return (
    <Suspense fallback={<div aria-busy="true" className="h-64" />}>
      <ResetPasswordForm />
    </Suspense>
  );
}
