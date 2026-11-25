"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { AdminApiError, postPublic } from "@/lib/admin/client";
import { ADMIN_HOME_PATH, BFF } from "@/lib/admin/contract";
import { FormError } from "./form-message";
import { inputClass, labelClass, linkClass, primaryButtonClass } from "./ui";

const GENERIC = "E-mail ou senha inválidos.";

export function LoginForm() {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    if (!email.trim() || !password) {
      setError("Informe e-mail e senha.");
      return;
    }

    setSubmitting(true);
    try {
      await postPublic(BFF.signIn, { email: email.trim(), password });
      // Full navigation: the proxy and the Server Components see the new cookies
      window.location.assign(ADMIN_HOME_PATH);
    } catch (e) {
      // 429/503 have their own (still generic) message; anything else is "wrong credentials"
      const known = e instanceof AdminApiError && (e.status === 429 || e.status === 503 || e.status === 0);
      setError(known ? (e as AdminApiError).message : GENERIC);
      setPassword("");
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-4" noValidate>
      <h1 className="text-xl font-bold tracking-tight">Entrar</h1>

      <div>
        <label htmlFor="email" className={labelClass}>
          E-mail
        </label>
        <input
          id="email"
          type="email"
          autoComplete="username"
          inputMode="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          className={inputClass}
        />
      </div>

      <div>
        <label htmlFor="password" className={labelClass}>
          Senha
        </label>
        <input
          id="password"
          type="password"
          autoComplete="current-password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          className={inputClass}
        />
      </div>

      <FormError message={error} />

      <button type="submit" disabled={submitting} className={primaryButtonClass}>
        {submitting ? "Entrando…" : "Entrar"}
      </button>

      <Link href="/admin/esqueci-minha-senha" className={linkClass}>
        Esqueci minha senha
      </Link>
    </form>
  );
}
