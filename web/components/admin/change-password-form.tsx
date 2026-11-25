"use client";

import { useState, type FormEvent } from "react";
import { adminFetch, AdminApiError } from "@/lib/admin/client";
import { BFF } from "@/lib/admin/contract";
import { passwordError } from "@/lib/admin/password";
import { FormError, FormSuccess } from "./form-message";
import { NewPasswordFields } from "./new-password-fields";
import { inputClass, labelClass, primaryButtonClass } from "./ui";

export function ChangePasswordForm() {
  const [current, setCurrent] = useState("");
  const [password, setPassword] = useState("");
  const [confirmation, setConfirmation] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [done, setDone] = useState(false);
  const [error, setError] = useState<string | null>(null);

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);
    setDone(false);

    if (!current) {
      setError("Informe a senha atual.");
      return;
    }
    const invalid = passwordError(password, confirmation);
    if (invalid) {
      setError(invalid);
      return;
    }
    if (password === current) {
      setError("A nova senha precisa ser diferente da atual.");
      return;
    }

    setSubmitting(true);
    try {
      await adminFetch(BFF.changePassword, {
        method: "POST",
        body: { currentPassword: current, newPassword: password },
      });
      setCurrent("");
      setPassword("");
      setConfirmation("");
      setDone(true);
    } catch (e) {
      setError(e instanceof AdminApiError ? e.message : "Algo deu errado. Tente novamente.");
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={onSubmit} className="flex max-w-md flex-col gap-4" noValidate>
      <div>
        <label htmlFor="current-password" className={labelClass}>
          Senha atual
        </label>
        <input
          id="current-password"
          type="password"
          autoComplete="current-password"
          value={current}
          onChange={(event) => setCurrent(event.target.value)}
          className={inputClass}
        />
      </div>

      <NewPasswordFields
        password={password}
        confirmation={confirmation}
        onPasswordChange={setPassword}
        onConfirmationChange={setConfirmation}
      />

      <FormError message={error} />
      {done && <FormSuccess>Senha alterada.</FormSuccess>}

      <button type="submit" disabled={submitting} className={primaryButtonClass}>
        {submitting ? "Salvando…" : "Trocar senha"}
      </button>
    </form>
  );
}
