import type { Metadata } from "next";
import { Suspense } from "react";
import { LoadingBlock } from "@/components/admin/data-states";
import { LicenseKeysManager } from "@/components/admin/license-keys-manager";

export const metadata: Metadata = { title: "Chaves de licença | Admin Software Online" };

export default function Page() {
  return (
    <div className="flex flex-col gap-6">
      <div>
        <h1 className="text-2xl font-bold tracking-tight">Chaves de licença</h1>
        <p className="mt-1 text-sm text-muted">
          As chaves ficam cifradas no banco e só aparecem aqui mascaradas. O cliente recebe a chave completa por e-mail.
        </p>
      </div>
      <Suspense fallback={<LoadingBlock label="Carregando chaves" />}>
        <LicenseKeysManager />
      </Suspense>
    </div>
  );
}
