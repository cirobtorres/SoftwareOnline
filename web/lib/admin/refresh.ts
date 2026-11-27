import { ErrorCode, STORE_AUTH } from "./contract";
import type { ClientInfo } from "./client-info";
import { callStore, isTokenPair, StoreError, type TokenPair } from "./store-http";

export type RefreshOutcome =
  | { ok: true; tokens: TokenPair }
  // invalid = expired/revoked/unknown refresh token; reuse = store detected a replayed token
  // (it revokes the whole family); unavailable = network/5xx, the session may still be fine
  | { ok: false; reason: "invalid" | "reuse" | "unavailable" };

/**
 * Single-flight refresh, per Next server process.
 *
 * Several requests of the same browser often arrive together with the same expired access
 * token (page + RSC payloads + prefetches + BFF calls from several tabs). Without this, each
 * one would send the same refresh token and every call after the first would look like a
 * replay to store-service (REFRESH_REUSE_DETECTED -> session revoked).
 *
 * - key   = the refresh token the browser sent
 * - value = Promise of the refresh in progress; after it settles the result is kept for
 *           RESULT_TTL_MS (15 s, the same as the store's tolerance window) so late parallel
 *           requests get the SAME new pair instead of calling store-service with an
 *           already-rotated token.
 *
 * The Map lives on globalThis because the proxy and the route handlers may be bundled
 * separately; within one process they then share it.
 *
 * Between DIFFERENT instances (several containers/pods) this Map does not help: the safety
 * net there is the tolerance window of store-service (SPEC §6.3): a just-rotated token
 * presented again within 15 s gets a working token instead of REFRESH_REUSE_DETECTED.
 * Both windows are 15 s (SPEC §7.4).
 */
const RESULT_TTL_MS = 15_000;

const globalStore = globalThis as typeof globalThis & {
  __soAdminRefreshFlights?: Map<string, Promise<RefreshOutcome>>;
};
const flights = (globalStore.__soAdminRefreshFlights ??= new Map());

/** @param client browser IP / User-Agent (recorded by the store on the new token) */
export function refreshTokens(refreshToken: string, client?: ClientInfo | null): Promise<RefreshOutcome> {
  const existing = flights.get(refreshToken);
  if (existing) return existing;

  const flight = callRefresh(refreshToken, client).then((outcome) => {
    if (!outcome.ok && outcome.reason === "unavailable") {
      flights.delete(refreshToken); // transient: let the next request try again
    } else {
      const timer = setTimeout(() => flights.delete(refreshToken), RESULT_TTL_MS);
      (timer as { unref?: () => void }).unref?.();
    }
    return outcome;
  });

  flights.set(refreshToken, flight);
  return flight;
}

async function callRefresh(refreshToken: string, client?: ClientInfo | null): Promise<RefreshOutcome> {
  try {
    const tokens = await callStore<unknown>(STORE_AUTH.refresh, {
      method: "POST",
      body: { refreshToken },
      client,
    });
    return isTokenPair(tokens) ? { ok: true, tokens } : { ok: false, reason: "unavailable" };
  } catch (error) {
    if (error instanceof StoreError && !error.unavailable) {
      return {
        ok: false,
        reason: error.code === ErrorCode.REFRESH_REUSE_DETECTED ? "reuse" : "invalid",
      };
    }
    return { ok: false, reason: "unavailable" };
  }
}
