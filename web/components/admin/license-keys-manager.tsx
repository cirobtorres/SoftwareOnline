"use client";

import Link from "next/link";
import { useRef, useState, type ChangeEvent, type FormEvent } from "react";
import { adminFetch, AdminApiError } from "@/lib/admin/client";
import { formatDateTime } from "@/lib/admin/format";
import {
  LICENSE_KEY_STATUS,
  type AdminLicenseKey,
  type LicenseKeyImportResult,
  type LicenseKeyStatus,
  type Page,
  type ProductStock,
} from "@/lib/admin/types";
import { useAdminQuery, type AdminQuery } from "@/lib/admin/use-admin-query";
import { ConfirmDialog } from "./confirm-dialog";
import { EmptyBlock, ErrorBlock, LoadingBlock } from "./data-states";
import { FormError, FormSuccess } from "./form-message";
import { Pagination } from "./pagination";
import { inputClass, labelClass, primaryButtonClass, secondaryButtonClass } from "./ui";
import { pageFromUrl, useUrlState } from "./use-url-state";

const PAGE_SIZE = 20;
const STATUSES = Object.keys(LICENSE_KEY_STATUS) as LicenseKeyStatus[];
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;
const MAX_FILE_BYTES = 1_000_000;

const badge = "inline-block rounded-full border px-2 py-0.5 text-xs font-semibold whitespace-nowrap";

/** /admin/chaves?produto=&status=&pagina= (needs <Suspense>: useSearchParams). */
export function LicenseKeysManager() {
  const { params, update } = useUrlState();
  const rawProduct = params.get("produto") ?? "";
  const productId = UUID.test(rawProduct) ? rawProduct : "";
  const rawStatus = params.get("status") ?? "";
  const status = STATUSES.includes(rawStatus as LicenseKeyStatus) ? rawStatus : "";
  const page = pageFromUrl(params);

  const stock = useAdminQuery<ProductStock[]>("/api/admin/license-keys/stock");
  const selected = stock.data?.find((item) => item.productId === productId) ?? null;

  const query = new URLSearchParams({ productId, page: String(page), size: String(PAGE_SIZE) });
  if (status) query.set("status", status);
  const keys = useAdminQuery<Page<AdminLicenseKey>>(productId ? `/api/admin/license-keys?${query}` : null);

  function refresh() {
    stock.reload();
    keys.reload();
  }

  return (
    <div className="flex flex-col gap-6">
      <StockSummary
        query={stock}
        productId={productId}
        onSelect={(id) => update({ produto: id, status: null, pagina: null })}
      />

      {productId && stock.data && !selected && (
        <EmptyBlock title="Produto não encontrado">Escolha um produto na lista acima.</EmptyBlock>
      )}

      {selected && (
        <>
          <ImportForm key={selected.productId} product={selected} onImported={refresh} />
          <KeysList
            product={selected}
            status={status}
            page={page}
            query={keys}
            onFilter={(next) => update({ status: next || null, pagina: null })}
            onPage={(next) => update({ pagina: next > 0 ? String(next + 1) : null })}
            onRevoked={refresh}
          />
        </>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- stock per product

function StockSummary({
  query,
  productId,
  onSelect,
}: {
  query: AdminQuery<ProductStock[]>;
  productId: string;
  onSelect: (productId: string) => void;
}) {
  const { data, error, loading, reload } = query;

  return (
    <section aria-label="Estoque de chaves por produto" className="overflow-hidden rounded-xl border border-line bg-surface">
      {loading && <LoadingBlock label="Carregando estoque" rows={3} />}
      {error && <ErrorBlock error={error} onRetry={reload} />}
      {data && data.length === 0 && (
        <EmptyBlock title="Nenhum produto cadastrado">
          <Link href="/admin/produtos/novo" className="underline">
            Cadastre um produto
          </Link>{" "}
          para importar as chaves dele.
        </EmptyBlock>
      )}
      {data && data.length > 0 && (
        <div className="overflow-x-auto">
          <table className="w-full text-left text-sm">
            <thead className="border-b border-line text-xs text-muted">
              <tr>
                <th scope="col" className="px-4 py-3 font-medium">Produto</th>
                <th scope="col" className="px-4 py-3 text-right font-medium">Disponíveis</th>
                <th scope="col" className="px-4 py-3 text-right font-medium">Reservadas</th>
                <th scope="col" className="px-4 py-3 text-right font-medium">Entregues</th>
                <th scope="col" className="px-4 py-3 text-right font-medium">Revogadas</th>
                <th scope="col" className="px-4 py-3 text-right font-medium">
                  <span className="sr-only">Ações</span>
                </th>
              </tr>
            </thead>
            <tbody className="divide-y divide-line">
              {data.map((item) => {
                const current = item.productId === productId;
                return (
                  <tr key={item.productId} className={current ? "bg-background" : undefined}>
                    <td className="px-4 py-3">
                      <p className="font-semibold">{item.productName}</p>
                      {!item.productActive && <p className="text-xs text-muted">Fora do catálogo</p>}
                    </td>
                    <td className="px-4 py-3 text-right">
                      {item.available === 0 ? (
                        <span className={`${badge} border-danger/30 bg-danger/5 text-danger`}>Esgotado</span>
                      ) : (
                        <span className="font-semibold">{item.available}</span>
                      )}
                    </td>
                    <td className="px-4 py-3 text-right text-muted">{item.reserved}</td>
                    <td className="px-4 py-3 text-right text-muted">{item.delivered}</td>
                    <td className="px-4 py-3 text-right text-muted">{item.revoked}</td>
                    <td className="px-4 py-3 text-right">
                      <button
                        type="button"
                        className={secondaryButtonClass}
                        aria-pressed={current}
                        onClick={() => onSelect(item.productId)}
                      >
                        {current ? "Selecionado" : "Gerenciar"}
                      </button>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  );
}

// ---------------------------------------------------------------- import

function ImportForm({ product, onImported }: { product: ProductStock; onImported: () => void }) {
  const [content, setContent] = useState("");
  const [fileName, setFileName] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [result, setResult] = useState<LicenseKeyImportResult | null>(null);
  const fileInput = useRef<HTMLInputElement>(null);

  async function onFile(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    if (!file) return;
    setError(null);
    if (file.size > MAX_FILE_BYTES) {
      setError("Arquivo grande demais (máximo de 1 MB por importação).");
      event.target.value = "";
      return;
    }
    // Read in the browser: the file only leaves it inside the import request
    setContent(await file.text());
    setFileName(file.name);
  }

  function clear() {
    setContent("");
    setFileName(null);
    if (fileInput.current) fileInput.current.value = "";
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!content.trim()) {
      setError("Cole as chaves ou escolha um arquivo.");
      return;
    }
    setBusy(true);
    setError(null);
    setResult(null);
    try {
      const answer = await adminFetch<LicenseKeyImportResult>("/api/admin/license-keys/import", {
        method: "POST",
        body: { productId: product.productId, content },
      });
      setResult(answer);
      clear(); // the keys do not stay on the screen after the import
      onImported();
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Não foi possível importar. Tente novamente.");
    } finally {
      setBusy(false);
    }
  }

  const lines = content ? content.split(/\r?\n/).filter((line) => line.trim()).length : 0;

  return (
    <section aria-labelledby="import-title" className="rounded-xl border border-line bg-surface p-5">
      <h2 id="import-title" className="text-lg font-semibold">
        Importar chaves de {product.productName}
      </h2>
      <p className="mt-1 text-sm text-muted">
        Uma chave por linha, ou um arquivo CSV (a chave na primeira coluna; um cabeçalho na primeira linha é ignorado).
        Chaves repetidas, mesmo já vendidas ou revogadas, são recusadas.
      </p>

      <form onSubmit={onSubmit} className="mt-4 flex flex-col gap-3">
        <div>
          <label htmlFor="license-keys" className={labelClass}>
            Chaves
          </label>
          <textarea
            id="license-keys"
            rows={6}
            value={content}
            onChange={(event) => {
              setContent(event.target.value);
              setFileName(null);
            }}
            spellCheck={false}
            autoComplete="off"
            placeholder={"XXXXX-XXXXX-XXXXX-XXXXX\nYYYYY-YYYYY-YYYYY-YYYYY"}
            className={`${inputClass} font-mono`}
            disabled={busy}
          />
          <p className="mt-1 text-xs text-muted">
            {fileName ? `Arquivo: ${fileName} · ` : ""}
            {lines} {lines === 1 ? "linha" : "linhas"}
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-3">
          <label className={`${secondaryButtonClass} cursor-pointer`}>
            Escolher arquivo CSV
            <input
              ref={fileInput}
              type="file"
              accept=".csv,.txt,text/csv,text/plain"
              className="sr-only"
              onChange={(event) => void onFile(event)}
              disabled={busy}
            />
          </label>
          {content && (
            <button type="button" className={secondaryButtonClass} onClick={clear} disabled={busy}>
              Limpar
            </button>
          )}
          <button type="submit" className={primaryButtonClass} disabled={busy}>
            {busy ? "Importando…" : "Importar"}
          </button>
        </div>

        <FormError message={error} />
        {result && <ImportResult result={result} />}
      </form>
    </section>
  );
}

function ImportResult({ result }: { result: LicenseKeyImportResult }) {
  const plural = (n: number, one: string, many: string) => `${n} ${n === 1 ? one : many}`;
  const summary = `${plural(result.imported, "importada", "importadas")}, ${plural(result.duplicates, "duplicada", "duplicadas")}, ${plural(result.invalid, "inválida", "inválidas")}.`;
  const lines = (values: number[], total: number) =>
    values.join(", ") + (total > values.length ? ` e mais ${total - values.length}` : "");

  return (
    <div className="flex flex-col gap-1">
      <FormSuccess>
        {summary}
        {result.ordersFulfilled > 0 &&
          ` ${plural(result.ordersFulfilled, "pedido que aguardava estoque foi atendido", "pedidos que aguardavam estoque foram atendidos")}.`}
      </FormSuccess>
      {result.duplicates > 0 && (
        <p className="text-xs text-muted">Linhas duplicadas: {lines(result.duplicateLines, result.duplicates)}</p>
      )}
      {result.invalid > 0 && (
        <p className="text-xs text-muted">
          Linhas inválidas (5 a 200 caracteres, sem espaços): {lines(result.invalidLines, result.invalid)}
        </p>
      )}
    </div>
  );
}

// ---------------------------------------------------------------- listing

function KeysList({
  product,
  status,
  page,
  query,
  onFilter,
  onPage,
  onRevoked,
}: {
  product: ProductStock;
  status: string;
  page: number;
  query: AdminQuery<Page<AdminLicenseKey>>;
  onFilter: (status: string) => void;
  onPage: (page: number) => void;
  onRevoked: () => void;
}) {
  const { data, error, loading, reload } = query;
  const [toRevoke, setToRevoke] = useState<AdminLicenseKey | null>(null);
  const [revoking, setRevoking] = useState(false);
  const [revokeError, setRevokeError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  async function confirmRevoke() {
    if (!toRevoke) return;
    setRevoking(true);
    setRevokeError(null);
    try {
      await adminFetch(`/api/admin/license-keys/${toRevoke.id}/revoke`, { method: "POST" });
      setNotice(`A chave ${toRevoke.maskedKey} foi revogada.`);
      setToRevoke(null);
      if (data && data.content.length === 1 && page > 0 && status === "AVAILABLE") onPage(page - 1);
      onRevoked();
    } catch (e) {
      setRevokeError(e instanceof AdminApiError ? e.message : "Não foi possível revogar. Tente novamente.");
    } finally {
      setRevoking(false);
    }
  }

  return (
    <section aria-labelledby="keys-title" className="flex flex-col gap-3">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <h2 id="keys-title" className="text-lg font-semibold">
          Chaves de {product.productName}
        </h2>
        <div>
          <label htmlFor="key-status" className={labelClass}>
            Status
          </label>
          <select id="key-status" value={status} onChange={(event) => onFilter(event.target.value)} className={inputClass}>
            <option value="">Todos</option>
            {STATUSES.map((value) => (
              <option key={value} value={value}>
                {LICENSE_KEY_STATUS[value].label}
              </option>
            ))}
          </select>
        </div>
      </div>

      {notice && <FormSuccess>{notice}</FormSuccess>}

      <div className="overflow-hidden rounded-xl border border-line bg-surface">
        {loading && <LoadingBlock label="Carregando chaves" />}
        {error && <ErrorBlock error={error} onRetry={reload} />}
        {data && data.content.length === 0 && (
          <EmptyBlock title={status ? "Nenhuma chave com este status" : "Nenhuma chave importada"}>
            {status ? "Escolha outro status." : "Importe as chaves acima para o produto poder ser vendido."}
          </EmptyBlock>
        )}
        {data && data.content.length > 0 && (
          <>
            <div className="overflow-x-auto">
              <table className="w-full text-left text-sm">
                <thead className="border-b border-line text-xs text-muted">
                  <tr>
                    <th scope="col" className="px-4 py-3 font-medium">Chave</th>
                    <th scope="col" className="px-4 py-3 font-medium">Status</th>
                    <th scope="col" className="px-4 py-3 font-medium">Pedido</th>
                    <th scope="col" className="px-4 py-3 font-medium">Importada em</th>
                    <th scope="col" className="px-4 py-3 text-right font-medium">Ações</th>
                  </tr>
                </thead>
                <tbody className="divide-y divide-line">
                  {data.content.map((key) => {
                    const info = LICENSE_KEY_STATUS[key.status] ?? { label: key.status, tone: "border-line text-muted" };
                    return (
                      <tr key={key.id}>
                        <td className="px-4 py-3 font-mono" aria-label={`Chave terminada em ${key.maskedKey.slice(-4)}`}>
                          {key.maskedKey}
                        </td>
                        <td className="px-4 py-3">
                          <span className={`${badge} ${info.tone}`}>{info.label}</span>
                        </td>
                        <td className="px-4 py-3">
                          {key.orderId ? (
                            <Link href={`/admin/vendas/${key.orderId}`} className="font-mono font-semibold underline">
                              {key.orderReference}
                            </Link>
                          ) : (
                            <span className="text-muted">—</span>
                          )}
                        </td>
                        <td className="px-4 py-3 whitespace-nowrap">{formatDateTime(key.createdAt)}</td>
                        <td className="px-4 py-3 text-right">
                          {key.status === "AVAILABLE" && (
                            <button
                              type="button"
                              className={`${secondaryButtonClass} text-danger`}
                              onClick={() => {
                                setNotice(null);
                                setRevokeError(null);
                                setToRevoke(key);
                              }}
                            >
                              Revogar
                            </button>
                          )}
                        </td>
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
            <Pagination page={data.page} totalPages={data.totalPages} totalElements={data.totalElements} onPage={onPage} />
          </>
        )}
      </div>

      <ConfirmDialog
        open={toRevoke !== null}
        title="Revogar chave?"
        confirmLabel="Revogar"
        busyLabel="Revogando…"
        busy={revoking}
        error={revokeError}
        onConfirm={confirmRevoke}
        onCancel={() => setToRevoke(null)}
      >
        <p>
          A chave <strong className="font-mono text-foreground">{toRevoke?.maskedKey}</strong> sai do estoque e nunca será
          vendida. Não dá para desfazer; a mesma chave também não pode ser importada de novo.
        </p>
      </ConfirmDialog>
    </section>
  );
}
