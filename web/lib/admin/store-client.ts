import { cookies } from "next/headers";
import { currentClientInfo } from "./client-info";
import { clearSessionCookies, writeSessionCookies } from "./cookies";
import { ACCESS_COOKIE, ErrorCode, REFRESH_COOKIE } from "./contract";
import { refreshTokens } from "./refresh";
import { callStore, StoreError, type StoreCall } from "./store-http";

/**
 * Server-side client for authenticated store-service calls (BFF handlers; Phase 3 admin
 * features should use this too). Sends `Authorization: Bearer <accessToken cookie>`.
 * On 401 TOKEN_EXPIRED it does ONE refresh (single-flight) and ONE retry, and updates the
 * cookies. Writing cookies only works in Route Handlers / Server Actions; in a Server
 * Component the retry still happens and the write is skipped (the proxy renews on the next
 * navigation anyway).
 */
export async function callStoreAsAdmin<T>(
  path: string,
  init: Omit<StoreCall, "accessToken"> = {},
): Promise<T> {
  const jar = await cookies();
  const accessToken = jar.get(ACCESS_COOKIE)?.value;

  try {
    return await callStore<T>(path, { ...init, accessToken });
  } catch (error) {
    if (!(error instanceof StoreError) || error.status !== 401 || error.code !== ErrorCode.TOKEN_EXPIRED) {
      throw error;
    }
  }

  const refreshToken = jar.get(REFRESH_COOKIE)?.value;
  if (!refreshToken) {
    throw new StoreError(401, ErrorCode.UNAUTHENTICATED, "Sessão", "sem refresh token");
  }

  const outcome = await refreshTokens(refreshToken, await currentClientInfo());
  if (!outcome.ok) {
    if (outcome.reason === "unavailable") {
      throw new StoreError(503, ErrorCode.STORE_UNAVAILABLE, "Sem conexão", "refresh indisponível");
    }
    safely(() => clearSessionCookies(jar));
    throw new StoreError(401, ErrorCode.SESSION_ENDED, "Sessão", `refresh recusado (${outcome.reason})`);
  }

  safely(() => writeSessionCookies(jar, outcome.tokens));
  return callStore<T>(path, { ...init, accessToken: outcome.tokens.accessToken });
}

function safely(write: () => void): void {
  try {
    write();
  } catch {
    // Server Component: cookies are read-only here
  }
}
