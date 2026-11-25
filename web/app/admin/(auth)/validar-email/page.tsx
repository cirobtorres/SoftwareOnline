import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmail } from "@/components/admin/verify-email";

export const metadata: Metadata = { title: "Validar e-mail | Admin Software Online" };

export default function Page() {
  // useSearchParams (inside VerifyEmail) needs a Suspense boundary
  return (
    <Suspense fallback={<div aria-busy="true" className="h-32" />}>
      <VerifyEmail />
    </Suspense>
  );
}
