import { decodeJwt } from "jose";
import { cookieSecure } from "./config";
import { ACCESS_COOKIE, ACCESS_TTL_SECONDS, REFRESH_COOKIE, REFRESH_TTL_SECONDS } from "./contract";
import type { TokenPair } from "./store-http";

type CookieOptions = {
  httpOnly: boolean;
  sameSite: "lax";
  path: string;
  secure: boolean;
  maxAge: number;
};

/** Both NextResponse.cookies (proxy) and `await cookies()` (route handlers) fit this. */
export type CookieWriter = {
  set(name: string, value: string, options: CookieOptions): unknown;
};

function options(maxAge: number): CookieOptions {
  return { httpOnly: true, sameSite: "lax", path: "/", secure: cookieSecure(), maxAge };
}

/** The access cookie dies together with the token, so the browser stops sending a dead JWT. */
function accessMaxAge(accessToken: string): number {
  try {
    const { exp } = decodeJwt(accessToken);
    const left = typeof exp === "number" ? exp - Math.floor(Date.now() / 1000) : 0;
    return left > 0 ? left : ACCESS_TTL_SECONDS;
  } catch {
    return ACCESS_TTL_SECONDS;
  }
}

export function writeSessionCookies(jar: CookieWriter, tokens: TokenPair): void {
  jar.set(ACCESS_COOKIE, tokens.accessToken, options(accessMaxAge(tokens.accessToken)));
  jar.set(
    REFRESH_COOKIE,
    tokens.refreshToken,
    options(tokens.refreshTokenExpiresIn ?? REFRESH_TTL_SECONDS),
  );
}

export function clearSessionCookies(jar: CookieWriter): void {
  jar.set(ACCESS_COOKIE, "", options(0));
  jar.set(REFRESH_COOKIE, "", options(0));
}
