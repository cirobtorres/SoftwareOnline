// Server-only settings of the admin area. Read lazily (at request time) so `next build`
// works without them. Never import this file from a client component.

function required(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`Variável de ambiente ${name} não definida (ver .env.example)`);
  return value;
}

/**
 * store-service base URL as seen from the Next server (not from the browser).
 * Default 127.0.0.1, not "localhost": Node may resolve localhost to ::1 (IPv6), while
 * docker-compose publishes the store only on 127.0.0.1:8080.
 */
export function storeServiceUrl(): string {
  return (process.env.STORE_SERVICE_URL || "http://127.0.0.1:8080").replace(/\/$/, "");
}

export function jwtSettings() {
  return {
    publicKeyPem: publicKeyPem(required("JWT_PUBLIC_KEY")),
    issuer: required("JWT_ISSUER"),
    audience: required("JWT_AUDIENCE"),
  };
}

/**
 * JWT_PUBLIC_KEY in the SPEC format (base64 of DER X.509/SPKI, same value as the store's
 * secrets/JWT_PUBLIC_KEY) becomes the PEM that jose expects. PEM text (one line with literal
 * "\n" or real line breaks) and base64 of a PEM file are accepted too.
 */
export function publicKeyPem(value: string): string {
  const text = value.trim().replace(/\\n/g, "\n");
  if (text.includes("-----BEGIN")) return text;

  const compact = text.replace(/\s/g, "");
  const decoded = Buffer.from(compact, "base64").toString("latin1");
  if (decoded.startsWith("-----BEGIN")) return decoded;

  const lines = compact.match(/.{1,64}/g) ?? [];
  return `-----BEGIN PUBLIC KEY-----\n${lines.join("\n")}\n-----END PUBLIC KEY-----\n`;
}

/**
 * Shared with the store (BFF_API_KEY): with it, the store trusts the X-Forwarded-For the BFF
 * sends (real browser IP for rate limiting and session records). Empty = not sent.
 */
export function bffApiKey(): string | null {
  return process.env.BFF_API_KEY || null;
}

/** false only for local http (localhost). Anything other than "false" means Secure. */
export function cookieSecure(): boolean {
  return process.env.ADMIN_COOKIE_SECURE !== "false";
}

/** Public origin of the site (e.g. https://softwareonline.com.br). Optional: falls back to the request URL. */
export function appOrigin(): string | null {
  return process.env.APP_ORIGIN?.replace(/\/$/, "") || null;
}
