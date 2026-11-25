"use client";

import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { useState, type FormEvent } from "react";
import { AdminApiError, postPublic } from "@/lib/admin/client";
import { BFF } from "@/lib/admin/contract";
import { passwordError } from "@/lib/admin/password";
import { FormError, FormSuccess } from "./form-message";
import { NewPasswordFields } from "./new-password-fields";
import { linkClass, primaryButtonClass } from "./ui";

/**
 * /admin/redefinir-senha?token=...            -> reset password (forgot password e-mail)
 * /admin/redefinir-senha?token=...&tipo=convite -> accept invite (first password)
 * Needs a <Suspense> around it (useSearchParams).
 */
export function ResetPasswordForm() {
  const params = useSearchParams();
  const token = params.get("token");
  const invite = params.get("tipo") === "convite";

  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const title = invite ? "Aceitar convite" : "Redefinir senha";

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    const invalid = passwordError(password, confirmation);
    if (invalid) {
      setError(invalid);
      return;
    }

    setSubmitting(true);
    try {
      await postPublic(invite ? BFF.acceptInvite : BFF.resetPassword, { token, password });
      setDone(true);
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Algo deu errado. Tente novamente.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <div className="flex flex-col gap-4">
      <h1 className="text-xl font-bold tracking-tight">{title}</h1>

      {!token ? (
        <>
          <FormError message="Link inválido. Abra o link do e-mail novamente ou peça um novo." />
          {!invite && (
            <Link href="/admin/esqueci-minha-senha" className={linkClass}>
              Pedir um novo link
            </Link>
          )}
        </>
      ) : done ? (
        <>
          <FormSuccess>{invite ? "Conta ativada." : "Senha alterada."} Entre com a nova senha.</FormSuccess>
          <Link href="/admin" className={primaryButtonClass + " text-center"}>
            Ir para o login
          </Link>
        </>
      ) : (
        <form onSubmit={onSubmit} className="flex flex-col gap-4" noValidate>
          {invite && <p className="text-sm text-muted">Crie a senha para acessar o painel.</p>}
          <NewPasswordFields
            label={invite ? "Senha" : "Nova senha"}
            password={password}
            confirmation={confirmation}
            onPasswordChange={setPassword}
            onConfirmationChange={setConfirmation}
          />
          <FormError message={error} />
          <button type="submit" disabled={submitting} className={primaryButtonClass}>
            {submitting ? "Salvando…" : invite ? "Criar senha" : "Salvar nova senha"}
          </button>
        </form>
      )}

      {!done && (
        <Link href="/admin" className={linkClass}>
          Voltar para o login
        </Link>
      )}
    </div>
  );
}
