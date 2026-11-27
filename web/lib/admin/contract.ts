// Contract of the admin area: cookie names, error codes, BFF routes and the store-service
// endpoints the BFF calls. Safe to import from client and server code (no env, no secrets).
//
// store-service contract: docs/SPEC.md §6.5 (endpoints) and §6.6 (error codes). Problems are
// RFC 9457 with an extra "code"; token responses are
// { accessToken, refreshToken, accessTokenExpiresIn, refreshTokenExpiresIn } (seconds).

export const ACCESS_COOKIE = "accessToken";
export const REFRESH_COOKIE = "refreshToken";

export const ACCESS_TTL_SECONDS = 15 * 60;
export const REFRESH_TTL_SECONDS = 30 * 24 * 60 * 60;

export const ADMIN_ROLE = "ADMIN";

export const ErrorCode = {
  // from store-service (Phase 1)
  TOKEN_EXPIRED: "TOKEN_EXPIRED",
  TOKEN_INVALID: "TOKEN_INVALID",
  TOKEN_REVOKED: "TOKEN_REVOKED",
  REFRESH_REUSE_DETECTED: "REFRESH_REUSE_DETECTED",
  REFRESH_TOKEN_INVALID: "REFRESH_TOKEN_INVALID",
  INVALID_CURRENT_PASSWORD: "INVALID_CURRENT_PASSWORD",
  VALIDATION_FAILED: "VALIDATION_FAILED",
  RATE_LIMITED: "RATE_LIMITED",
  // produced by the BFF / proxy
  UNAUTHENTICATED: "UNAUTHENTICATED",
  SESSION_ENDED: "SESSION_ENDED",
  INVALID_CREDENTIALS: "INVALID_CREDENTIALS",
  INVALID_TOKEN: "INVALID_TOKEN",
  INVALID_PASSWORD: "INVALID_PASSWORD",
  INVALID_REQUEST: "INVALID_REQUEST",
  TOO_MANY_ATTEMPTS: "TOO_MANY_ATTEMPTS",
  FORBIDDEN_ORIGIN: "FORBIDDEN_ORIGIN",
  NOT_FOUND: "NOT_FOUND",
  STORE_UNAVAILABLE: "STORE_UNAVAILABLE",
} as const;

/** store-service endpoints called by the BFF (server side only). */
export const STORE_AUTH = {
  login: "/api/admin/auth/login",
  refresh: "/api/admin/auth/refresh",
  logout: "/api/admin/auth/logout",
  logoutAll: "/api/admin/auth/logout-all",
  me: "/api/admin/auth/me",
  forgotPassword: "/api/admin/auth/forgot-password",
  resetPassword: "/api/admin/auth/reset-password",
  acceptInvite: "/api/admin/auth/accept-invite",
  verifyEmail: "/api/admin/auth/verify-email",
  resendVerification: "/api/admin/auth/resend-verification",
  changePassword: "/api/admin/auth/change-password",
} as const;

/** BFF routes the browser calls. */
export const BFF = {
  signIn: "/api/admin/auth/sign-in",
  signOut: "/api/admin/auth/sign-out",
  signOutAll: "/api/admin/auth/sign-out-all",
  refresh: "/api/admin/auth/refresh",
  session: "/api/admin/auth/session",
  forgotPassword: "/api/admin/auth/forgot-password",
  resetPassword: "/api/admin/auth/reset-password",
  acceptInvite: "/api/admin/auth/accept-invite",
  verifyEmail: "/api/admin/auth/verify-email",
  resendVerification: "/api/admin/auth/resend-verification",
  changePassword: "/api/admin/auth/change-password",
} as const;

export const ADMIN_LOGIN_PATH = "/admin";
export const ADMIN_HOME_PATH = "/admin/painel";

/** Path that matches no route: the proxy rewrites here to answer the real 404. */
export const NOT_FOUND_PATH = "/__nao-encontrado";

const PUBLIC_PAGES = new Set([
  "/admin",
  "/admin/esqueci-minha-senha",
  "/admin/validar-email",
  "/admin/redefinir-senha",
]);

// sign-out is public so it can always clear the cookies, even with a dead session.
// session, sign-out-all and change-password are protected (the proxy renews the token for them).
const PUBLIC_BFF = new Set<string>([
  BFF.signIn,
  BFF.signOut,
  BFF.refresh,
  BFF.forgotPassword,
  BFF.resetPassword,
  BFF.acceptInvite,
  BFF.verifyEmail,
  BFF.resendVerification,
]);

export function isPublicAdminPath(pathname: string): boolean {
  const path = pathname.replace(/\/+$/, "") || "/";
  return PUBLIC_PAGES.has(path) || PUBLIC_BFF.has(path);
}

export type AdminUser = {
  id: string;
  email: string | null;
  name: string | null;
  role: string;
};

/** Timing of the current access token, in epoch milliseconds. */
export type SessionTiming = { issuedAt: number; expiresAt: number };

export type SessionInfo = SessionTiming & { user: AdminUser };
