"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useEffect, useState, type FormEvent } from "react";
import { AdminApiError, postPublic } from "@/lib/admin/client";
import { BFF } from "@/lib/admin/contract";
import { isValidEmail } from "@/lib/format";
import { FormError, FormSuccess } from "./form-message";
import { inputClass, labelClass, linkClass, primaryButtonClass } from "./ui";

type State = "checking" | "verified" | "failed" | "missing";

// The token is single-use: React StrictMode / remounts must not send it twice.
const attempts = new Map<string, Promise<void>>();

function verifyOnce(token: string): Promise<void> {
  let attempt = attempts.get(token);
  if (!attempt) {
    attempt = postPublic(BFF.verifyEmail, { token });
    attempts.set(token, attempt);
  }
  return attempt;
}

/** /admin/validar-email?token=... (needs a <Suspense> around it: useSearchParams). */
export function VerifyEmail() {
  const token = useSearchParams().get("token");
  const [state, setState] = useState<State>(token ? "checking" : "missing");
  const [message, setMessage] = useState<string | null>(null);

  useEffect(() => {
    if (!token) return;
    let active = true;
    verifyOnce(token)
      .then(() => active && setState("verified"))
      .catch((e) => {
        if (!active) return;
        setMessage(e instanceof AdminApiError ? e.message : null);
        setState("failed");
      });
    return () => {
      active = false;
    };
  }, [token]);

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold tracking-tight">Validação de e-mail</h1>

      {state === "checking" && (
        <p aria-busy="true" className="text-sm text-muted">
          Validando seu e-mail…
        </p>
      )}

      {state === "verified" && (
        <>
          <FormSuccess>E-mail confirmado. Você já pode entrar.</FormSuccess>
          <Link href="/admin" className={primaryButtonClass + " text-center"}>
            Ir para o login
          </Link>
        </>
      )}

      {(state === "failed" || state === "missing") && (
        <>
          <FormError message={message ?? "Este link é inválido ou expirou."} />
          <ResendVerification />
        </>
      )}

      <Link href="/admin" className={linkClass}>
        Voltar para o login
      </Link>
    </div>
  );
}

function ResendVerification() {
  const [email, setEmail] = useState("");
  const [sent, setSent] = useState(false);
  const [submitting, setSubmitting] = useState(false);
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
      await postPublic(BFF.resendVerification, { email: email.trim() });
      setSent(true);
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Algo deu errado. Tente novamente.");
    } finally {
      setSubmitting(false);
    }
  }

  if (sent) {
    return <FormSuccess>Se o e-mail estiver cadastrado e ainda não confirmado, enviamos um novo link.</FormSuccess>;
  }

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-3" noValidate>
      <div>
        <label htmlFor="email" className={labelClass}>
          Receber um novo link
        </label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          inputMode="email"
          placeholder="seu e-mail"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          className={inputClass}
        />
      </div>
      <FormError message={error} />
      <button type="submit" disabled={submitting} className={primaryButtonClass}>
        {submitting ? "Enviando…" : "Reenviar verificação"}
      </button>
    </form>
  );
}
