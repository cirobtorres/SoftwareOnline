import { STORE_AUTH, type SessionInfo } from "@/lib/admin/contract";
import { json } from "@/lib/admin/http";
import { timingOf } from "@/lib/admin/jwt";
import { requireAdmin } from "@/lib/admin/session";
import { callStoreAsAdmin } from "@/lib/admin/store-client";

type Me = { id: string; email: string; role: string; emailVerified: boolean; lastLoginAt: string | null };

/**
 * Token timing (from the verified JWT) + basic user data from store-service GET /me (the JWT
 * has no e-mail, SPEC §6.2). Never returns the token itself.
 * Protected: if the access token expired, the proxy already renewed it in this request.
 * If /me fails, the timing still goes out (SessionKeeper keeps working) with email null.
 */
export async function GET() {
  const auth = await requireAdmin();
  if (!auth.ok) return auth.response;

  const { claims } = auth.session;
  const me = await callStoreAsAdmin<Me>(STORE_AUTH.me).catch(() => null);

  const body: SessionInfo = {
    ...timingOf(claims),
    user: {
      id: me?.id ?? claims.sub,
      email: me?.email ?? null,
      name: null,
      role: me?.role ?? "ADMIN",
    },
  };
  return json(body);
}
