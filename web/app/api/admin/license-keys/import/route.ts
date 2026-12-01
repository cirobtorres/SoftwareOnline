import { adminRoute, isUuid } from "@/lib/admin/bff";
import { json, problem, readJson, str } from "@/lib/admin/http";
import { callStoreAsAdmin } from "@/lib/admin/store-client";
import type { LicenseKeyImportResult } from "@/lib/admin/types";

// Same limit as store-service (LicenseKeyImportRequest): 1 MB of text per import
const MAX_CONTENT = 1_000_000;

/**
 * { productId, content }: one key per line, or CSV (first column). The keys only pass through
 * here on the way to store-service: never logged, never sent back (the answer has counts and
 * line numbers only).
 */
export function POST(request: Request) {
  return adminRoute(request, async () => {
    const body = await readJson(request);
    const productId = str(body.productId);
    const content = typeof body.content === "string" ? body.content : "";
    if (!isUuid(productId)) return problem(400, "INVALID_REQUEST", "Escolha um produto.", "Dados inválidos");
    if (!content.trim()) return problem(400, "INVALID_REQUEST", "Cole as chaves ou escolha um arquivo.", "Dados inválidos");
    if (content.length > MAX_CONTENT) {
      return problem(400, "INVALID_REQUEST", "Conteúdo grande demais (máximo de 1 MB por importação).", "Dados inválidos");
    }
    return json(
      await callStoreAsAdmin<LicenseKeyImportResult>("/api/admin/license-keys/import", {
        method: "POST",
        body: { productId, content },
      }),
    );
  });
}
