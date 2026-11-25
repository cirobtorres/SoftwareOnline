import { errors, importSPKI, jwtVerify, type JWTPayload } from "jose";
import { jwtSettings } from "./config";
import { ACCESS_TTL_SECONDS, ADMIN_ROLE, type SessionTiming } from "./contract";

export type AdminClaims = JWTPayload & {
  sub: string;
  exp: number;
  role?: string;
  roles?: string[];
  email?: string;
  name?: string;
};

export type TokenCheck =
  | { status: "valid"; claims: AdminClaims }
  // Signature, iss and aud are good; only exp failed. jose validates the signature first and
  // checks iss/aud before exp, so an "expired" result proves the token was issued by us.
  | { status: "expired"; claims: AdminClaims }
  | { status: "invalid" };

let keyPromise: ReturnType<typeof importSPKI> | null = null;

function publicKey() {
  if (!keyPromise) {
    keyPromise = importSPKI(jwtSettings().publicKeyPem, "RS256");
    keyPromise.catch(() => {
      keyPromise = null; // bad PEM: try again on the next request instead of caching the failure
    });
  }
  return keyPromise;
}

/** Verifies an access token (RS256 with the PUBLIC key): signature, exp, iss and aud. */
export async function checkAccessToken(token: string | null | undefined): Promise<TokenCheck> {
  if (!token) return { status: "invalid" };
  const { issuer, audience } = jwtSettings();

  try {
    const { payload } = await jwtVerify(token, await publicKey(), {
      algorithms: ["RS256"],
      issuer,
      audience,
      requiredClaims: ["sub", "exp"],
    });
    return { status: "valid", claims: payload as AdminClaims };
  } catch (error) {
    if (error instanceof errors.JWTExpired) {
      return { status: "expired", claims: error.payload as AdminClaims };
    }
    return { status: "invalid" };
  }
}

/** Token lifetime in epoch ms (what the client uses to schedule the proactive refresh). */
export function timingOf(claims: AdminClaims): SessionTiming {
  const expiresAt = claims.exp * 1000;
  const issuedAt = typeof claims.iat === "number" ? claims.iat * 1000 : expiresAt - ACCESS_TTL_SECONDS * 1000;
  return { issuedAt, expiresAt };
}

/** Accepts "role": "ADMIN" or "roles": ["ADMIN"] (with or without Spring's ROLE_ prefix). */
export function isAdmin(claims: AdminClaims): boolean {
  const roles = [claims.role, ...(Array.isArray(claims.roles) ? claims.roles : [])];
  return roles.some((role) => role === ADMIN_ROLE || role === `ROLE_${ADMIN_ROLE}`);
}
