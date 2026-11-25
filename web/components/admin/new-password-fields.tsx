"use client";

import { PASSWORD_RULES } from "@/lib/admin/password";
import { inputClass, labelClass } from "./ui";

/** New password + confirmation, with the policy checklist updating as the user types. */
export function NewPasswordFields({
  password,
  confirmation,
  onPasswordChange,
  onConfirmationChange,
  label = "Nova senha",
}: {
  password: string;
  confirmation: string;
  onPasswordChange: (value: string) => void;
  onConfirmationChange: (value: string) => void;
  label?: string;
}) {
  return (
    <>
      <div>
        <label htmlFor="new-password" className={labelClass}>
          {label}
        </label>
        <input
          id="new-password"
          type="password"
          autoComplete="new-password"
          maxLength={16}
          value={password}
          onChange={(event) => onPasswordChange(event.target.value)}
          aria-describedby="password-rules"
          className={inputClass}
        />
        <ul id="password-rules" className="mt-2 grid gap-0.5 text-xs">
          {PASSWORD_RULES.map((rule) => {
            const ok = rule.test(password);
            return (
              <li key={rule.id} className={ok ? "text-ok" : "text-muted"}>
                <span aria-hidden="true">{ok ? "✓" : "•"}</span> {rule.label}
                <span className="sr-only">{ok ? " (atendido)" : " (pendente)"}</span>
              </li>
            );
          })}
        </ul>
      </div>

      <div>
        <label htmlFor="new-password-confirmation" className={labelClass}>
          Confirme a nova senha
        </label>
        <input
          id="new-password-confirmation"
          type="password"
          autoComplete="new-password"
          maxLength={16}
          value={confirmation}
          onChange={(event) => onConfirmationChange(event.target.value)}
          className={inputClass}
        />
      </div>
    </>
  );
}
