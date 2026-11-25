// Password policy (same as store-service, Phase 1). Used by the forms and by the BFF.

export type PasswordRule = { id: string; label: string; test: (password: string) => boolean };

export const PASSWORD_RULES: PasswordRule[] = [
  { id: "length", label: "Entre 8 e 16 caracteres", test: (p) => p.length >= 8 && p.length <= 16 },
  { id: "lower", label: "Uma letra minúscula", test: (p) => /[a-z]/.test(p) },
  { id: "upper", label: "Uma letra maiúscula", test: (p) => /[A-Z]/.test(p) },
  { id: "digit", label: "Um número", test: (p) => /[0-9]/.test(p) },
  { id: "special", label: "Um caractere especial (ex.: ! @ # $ %)", test: (p) => /[^A-Za-z0-9\s]/.test(p) },
];

export function failedRules(password: string): PasswordRule[] {
  return PASSWORD_RULES.filter((rule) => !rule.test(password));
}

/** First problem to show on submit, or null when the password is acceptable. */
export function passwordError(password: string, confirmation?: string): string | null {
  const failed = failedRules(password);
  if (failed.length > 0) {
    return `A senha precisa ter: ${failed.map((rule) => rule.label.toLowerCase()).join(", ")}.`;
  }
  if (confirmation !== undefined && confirmation !== password) {
    return "As senhas não são iguais.";
  }
  return null;
}
