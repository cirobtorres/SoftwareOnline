// Who is calling the BFF: browser IP and User-Agent, forwarded to store-service (SPEC §6.4).
// Server-only.

export type ClientInfo = { ip: string | null; userAgent: string | null };

const IP = /^[0-9A-Fa-f:.]{2,45}$/;

/**
 * The left-most X-Forwarded-For is the browser, as written by the reverse proxy in front of
 * Next. In production that proxy must OVERWRITE the header (not append to what the browser
 * sent), otherwise a client could choose its own IP.
 */
export function clientInfoFrom(headers: Headers): ClientInfo {
  const forwarded = headers.get("x-forwarded-for")?.split(",")[0]?.trim() || headers.get("x-real-ip")?.trim() || "";
  const userAgent = headers.get("user-agent");
  return {
    ip: IP.test(forwarded) ? forwarded : null,
    userAgent: userAgent ? userAgent.slice(0, 512) : null,
  };
}

/** In Route Handlers / Server Components: the current request. Elsewhere (proxy): null. */
export async function currentClientInfo(): Promise<ClientInfo | null> {
  try {
    const { headers } = await import("next/headers");
    return clientInfoFrom(await headers());
  } catch {
    return null;
  }
}
