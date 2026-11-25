import type { SessionInfo } from "@/lib/admin/contract";
import { json } from "@/lib/admin/http";
import { timingOf } from "@/lib/admin/jwt";
import { requireAdmin } from "@/lib/admin/session";

/**
 * Token timing + basic user data, read from the verified JWT claims (no store-service call,
 * so polling it is cheap). Never returns the token itself.
 * Protected: if the access token expired, the proxy already renewed it in this request.
 */
export async function GET() {
  const auth = await requireAdmin();
  if (!auth.ok) return auth.response;

  const { claims } = auth.session;
  const body: SessionInfo = {
    ...timingOf(claims),
    user: {
      id: claims.sub,
      email: typeof claims.email === "string" ? claims.email : null,
      name: typeof claims.name === "string" ? claims.name : null,
      role: "ADMIN",
    },
  };
  return json(body);
}
