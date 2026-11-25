import { cookies } from "next/headers";
import { clearSessionCookies } from "@/lib/admin/cookies";
import { ACCESS_COOKIE, REFRESH_COOKIE, STORE_AUTH } from "@/lib/admin/contract";
import { crossSiteRejection, noContent } from "@/lib/admin/http";
import { callStore } from "@/lib/admin/store-http";

// Public on purpose: it must clear the cookies even when the session is already dead.
export async function POST(request: Request) {
  const rejected = crossSiteRejection(request);
  if (rejected) return rejected;

  const jar = await cookies();
  const refreshToken = jar.get(REFRESH_COOKIE)?.value;
  const accessToken = jar.get(ACCESS_COOKIE)?.value;

  if (refreshToken) {
    // Best effort: revoke this device's refresh token. The cookies go away regardless.
    await callStore(STORE_AUTH.logout, { method: "POST", body: { refreshToken }, accessToken }).catch((error) =>
      console.warn("[admin-bff] logout failed", error),
    );
  }

  clearSessionCookies(jar);
  return noContent();
}
