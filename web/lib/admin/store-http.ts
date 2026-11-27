import { clientInfoFrom, currentClientInfo, type ClientInfo } from "./client-info";
import { bffApiKey, storeServiceUrl } from "./config";
import { ErrorCode } from "./contract";

/** Tokens returned by store-service on login / refresh (and maybe on change-password). */
export type TokenPair = {
  accessToken: string;
  refreshToken: string;
  /** seconds; optional, defaults to REFRESH_TTL_SECONDS */
  refreshTokenExpiresIn?: number;
};

export function isTokenPair(value: unknown): value is TokenPair {
  const v = value as Partial<TokenPair> | null;
  return typeof v?.accessToken === "string" && typeof v?.refreshToken === "string";
}

/** Error answered by store-service (problem detail) or a network failure (status 0). */
export class StoreError extends Error {
  readonly status: number;
  readonly code: string | null;
  readonly title: string;
  /** Field -> message, from store-service validation problems (400). */
  readonly errors: Record<string, string> | null;

  constructor(
    status: number,
    code: string | null,
    title: string,
    detail: string,
    errors: Record<string, string> | null = null,
  ) {
    super(detail);
    this.name = "StoreError";
    this.status = status;
    this.code = code;
    this.title = title;
    this.errors = errors;
  }

  get unavailable(): boolean {
    return this.status === 0 || this.status >= 500;
  }
}

export type StoreCall = {
  method?: string;
  body?: unknown;
  accessToken?: string;
  /** Browser IP / User-Agent. Default: read from the current request (Route Handlers). */
  client?: ClientInfo | null;
};

export { clientInfoFrom };

type Problem = { title?: string; detail?: string; code?: string; errors?: Record<string, string> };

/** One raw call to store-service. No refresh logic here (see store-client.ts). */
export async function callStore<T>(path: string, init: StoreCall = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: "application/json" };
  if (init.body !== undefined) headers["Content-Type"] = "application/json";
  if (init.accessToken) headers.Authorization = `Bearer ${init.accessToken}`;

  // SPEC §6.4: the store only trusts X-Forwarded-For together with X-Bff-Api-Key
  const client = init.client === undefined ? await currentClientInfo() : init.client;
  const key = bffApiKey();
  if (key) headers["X-Bff-Api-Key"] = key;
  if (client?.ip) headers["X-Forwarded-For"] = client.ip;
  if (client?.userAgent) headers["User-Agent"] = client.userAgent;

  const url = `${storeServiceUrl()}${path}`;
  let response: Response;
  try {
    response = await fetch(url, {
      method: init.method ?? "GET",
      headers,
      body: init.body !== undefined ? JSON.stringify(init.body) : undefined,
      cache: "no-store",
      signal: AbortSignal.timeout(10_000),
    });
  } catch (error) {
    // Keep the real reason in the log (ECONNREFUSED, ENOTFOUND, timeout...): it is what tells
    // a wrong STORE_SERVICE_URL from a store that did not start
    throw new StoreError(0, ErrorCode.STORE_UNAVAILABLE, "Sem conexão", `store-service inacessível em ${url}: ${describe(error)}`);
  }

  if (!response.ok) {
    const problem = (await response.json().catch(() => null)) as Problem | null;
    throw new StoreError(
      response.status,
      problem?.code ?? null,
      problem?.title ?? "Erro",
      problem?.detail ?? `store-service respondeu ${response.status}`,
      problem?.errors && typeof problem.errors === "object" ? problem.errors : null,
    );
  }

  const text = await response.text();
  return (text ? JSON.parse(text) : undefined) as T;
}

/** "TypeError: fetch failed" hides the useful part in `cause` (e.g. connect ECONNREFUSED ::1:8080). */
function describe(error: unknown): string {
  const parts: string[] = [];
  for (let current = error, depth = 0; current && depth < 4; depth++) {
    const e = current as { name?: string; message?: string; code?: string; cause?: unknown };
    parts.push([e.code, e.message ?? String(current)].filter(Boolean).join(" "));
    current = e.cause;
  }
  return parts.join(" <- ");
}
