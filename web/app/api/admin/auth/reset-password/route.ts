import { STORE_AUTH } from "@/lib/admin/contract";
import { setPasswordWithToken } from "@/lib/admin/set-password";

export function POST(request: Request) {
  return setPasswordWithToken(request, STORE_AUTH.resetPassword);
}
