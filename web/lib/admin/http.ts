import { NextResponse } from "next/server";
import { appOrigin } from "./config";
import { ErrorCode } from "./contract";
import { StoreError } from "./store-http";

const NO_STORE = { "Cache-Control": "no-store" };

/** RFC 9457-like answer of the BFF. `detail` is always safe to show to the user. */
export function problem(status: number, code: string, detail: string, title = "Erro"): NextResponse {
  return NextResponse.json({ title, detail, code }, { status, headers: NO_STORE });
}

export function json(data: unknown, status = 200): NextResponse {
  return NextResponse.json(data, { status, headers: NO_STORE });
}

export function noContent(): NextResponse {
  return new NextResponse(null, { status: 204, headers: NO_STORE });
}

/**
 * CSRF barrier for every non-GET BFF route. SameSite=Lax already blocks cross-site POSTs with
 * cookies; this also blocks same-site (other subdomain) and old browsers.
 * - Sec-Fetch-Site (set by the browser, pages cannot forge it) must be "same-origin";
 * - without it, Origin must equal APP_ORIGIN (or the request origin);
 * - neither header: rejected.
 */
export function crossSiteRejection(request: Request): NextResponse | null {
  const site = request.headers.get("sec-fetch-site");
  if (site) return site === "same-origin" ? null : forbiddenOrigin();

  const origin = request.headers.get("origin");
  const expected = appOrigin() ?? new URL(request.url).origin;
  return origin && origin === expected ? null : forbiddenOrigin();
}

function forbiddenOrigin(): NextResponse {
  return problem(403, ErrorCode.FORBIDDEN_ORIGIN, "Requisição recusada.");
}

export async function readJson(request: Request): Promise<Record<string, unknown>> {
  const body = (await request.json().catch(() => null)) as unknown;
  return body && typeof body === "object" ? (body as Record<string, unknown>) : {};
}

export function str(value: unknown): string {
  return typeof value === "string" ? value : "";
}

/** store-service down or broken: never leak its message. Returns null for other errors. */
export function unavailableResponse(error: unknown): NextResponse | null {
  if (error instanceof StoreError && !error.unavailable) return null;
  console.error("[admin-bff] store-service failure:", error instanceof Error ? error.message : error);
  return problem(
    503,
    ErrorCode.STORE_UNAVAILABLE,
    "Serviço indisponível no momento. Tente novamente em instantes.",
  );
}

export function tooManyAttempts(error: unknown): NextResponse | null {
  return error instanceof StoreError && error.status === 429
    ? problem(429, ErrorCode.TOO_MANY_ATTEMPTS, "Muitas tentativas. Aguarde alguns minutos e tente de novo.")
    : null;
}
