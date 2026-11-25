import type { Metadata } from "next";
import { ForgotPasswordForm } from "@/components/admin/forgot-password-form";

export const metadata: Metadata = { title: "Esqueci minha senha | Admin Software Online" };

export default function Page() {
  return <ForgotPasswordForm />;
}
