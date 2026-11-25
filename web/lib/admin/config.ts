// Server-only settings of the admin area. Read lazily (at request time) so `next build`
// works without them. Never import this file from a client component.

function required(name: string): string {
  const value = process.env[name];
  if (!value) throw new Error(`Variável de ambiente ${name} não definida (ver .env.example)`);
  return value;
}

/** store-service base URL as seen from the Next server (not from the browser). */
export function storeServiceUrl(): string {
  return (process.env.STORE_SERVICE_URL ?? "http://localhost:8080").replace(/\/$/, "");
}

export function jwtSettings() {
  return {
    // .env files usually carry the PEM in one line with literal "\n"
    publicKeyPem: required("JWT_PUBLIC_KEY").replace(/\\n/g, "\n"),
    issuer: required("JWT_ISSUER"),
    audience: required("JWT_AUDIENCE"),
  };
}

/** false only for local http (localhost). Anything other than "false" means Secure. */
export function cookieSecure(): boolean {
  return process.env.ADMIN_COOKIE_SECURE !== "false";
}

/** Public origin of the site (e.g. https://softwareonline.com.br). Optional: falls back to the request URL. */
export function appOrigin(): string | null {
  return process.env.APP_ORIGIN?.replace(/\/$/, "") || null;
}
