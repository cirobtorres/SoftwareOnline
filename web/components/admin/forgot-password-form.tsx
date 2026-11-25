"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { AdminApiError, postPublic } from "@/lib/admin/client";
import { BFF } from "@/lib/admin/contract";
import { isValidEmail } from "@/lib/format";
import { FormError, FormSuccess } from "./form-message";
import { inputClass, labelClass, linkClass, primaryButtonClass } from "./ui";

export function ForgotPasswordForm() {
  const [email, setEmail] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [sent, setSent] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    if (!isValidEmail(email)) {
      setError("Informe um e-mail válido.");
      return;
    }

    setSubmitting(true);
    try {
      await postPublic(BFF.forgotPassword, { email: email.trim() });
      setSent(true);
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Algo deu errado. Tente novamente.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold tracking-tight">Esqueci minha senha</h1>

      {sent ? (
        <FormSuccess>
          Se existir uma conta com esse e-mail, enviamos um link para criar uma nova senha. Confira também a
          caixa de spam.
        </FormSuccess>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4" noValidate>
          <p className="text-sm text-muted">Informe o e-mail da sua conta para receber o link de redefinição.</p>
          <div>
            <label htmlFor="email" className={labelClass}>
              E-mail
            </label>
            <input
              id="email"
              type="email"
              autoComplete="email"
              inputMode="email"
              value={email}
              onChange={(event) => setEmail(event.target.value)}
              className={inputClass}
            />
          </div>
          <FormError message={error} />
          <button type="submit" disabled={submitting} className={primaryButtonClass}>
            {submitting ? "Enviando…" : "Enviar link"}
          </button>
        </form>
      )}

      <Link href="/admin" className={linkClass}>
        Voltar para o login
      </Link>
    </div>
  );
}
