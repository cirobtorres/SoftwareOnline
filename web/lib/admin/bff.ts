import { cookies } from "next/headers";
import type { NextResponse } from "next/server";
import { clearSessionCookies } from "./cookies";
import { ErrorCode } from "./contract";
import { crossSiteRejection, json, problem, unavailableResponse } from "./http";
import { requireAdmin } from "./session";
import { StoreError } from "./store-http";

/**
 * Wrapper of the protected BFF routes of the painel (products, orders...):
 * same-origin check on non-GET, ADMIN check (second barrier after proxy.ts), and
 * store-service errors translated to safe pt-BR answers.
 * Inside `run`, call store-service with callStoreAsAdmin (Bearer + 1 refresh + 1 retry).
 */
export async function adminRoute(request: Request, run: () => Promise<NextResponse>): Promise<NextResponse> {
  if (request.method !== "GET" && request.method !== "HEAD") {
    const rejected = crossSiteRejection(request);
    if (rejected) return rejected;
  }

  const auth = await requireAdmin();
  if (!auth.ok) return auth.response;

  try {
    return await run();
  } catch (error) {
    return storeErrorResponse(error);
  }
}

export async function storeErrorResponse(error: unknown): Promise<NextResponse> {
  const unavailable = unavailableResponse(error);
  if (unavailable) return unavailable;
  const e = error as StoreError;

  switch (e.status) {
    case 400:
    case 422:
      // Spring's own 400 (bad UUID, unknown enum...) comes in English: keep it generic
      return json(
        {
          title: "Dados inválidos",
          detail: e.title === "Bad Request" ? "Parâmetros inválidos." : e.message,
          code: e.code ?? ErrorCode.INVALID_REQUEST,
          errors: e.errors ?? undefined,
        },
        400,
      );
    case 401:
      clearSessionCookies(await cookies());
      return problem(401, ErrorCode.SESSION_ENDED, "Faça login novamente.");
    case 403:
    case 404:
      return notFound();
    case 409:
      return problem(409, e.code ?? "CONFLICT", e.message, e.title);
    default:
      console.error("[admin-bff] unexpected store-service answer", e);
      return problem(500, "INTERNAL", "Algo deu errado. Tente novamente.");
  }
}

export function notFound(): NextResponse {
  return problem(404, ErrorCode.NOT_FOUND, "Não encontrado.");
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

export const isUuid = (value: string): boolean => UUID.test(value);

/** Forwards only the listed query parameters (non-empty) to store-service. */
export function forwardQuery(request: Request, names: readonly string[]): string {
  const source = new URL(request.url).searchParams;
  const target = new URLSearchParams();
  for (const name of names) {
    const value = source.get(name)?.trim();
    if (value) target.set(name, value);
  }
  const query = target.toString();
  return query ? `?${query}` : "";
}
