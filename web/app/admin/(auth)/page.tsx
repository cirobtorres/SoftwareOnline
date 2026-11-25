import type { Metadata } from "next";
import { LoginForm } from "@/components/admin/login-form";

export const metadata: Metadata = { title: "Entrar | Admin Software Online" };

// /admin. An already authenticated admin is redirected to /admin/painel by proxy.ts.
export default function Page() {
  return <LoginForm />;
}
