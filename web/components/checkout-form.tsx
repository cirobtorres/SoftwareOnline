"use client";

import { useState, type FormEvent } from "react";
import { checkout, messageOf } from "@/lib/api";
import { isValidEmail } from "@/lib/format";
import { orderTokenStore, payerEmailStore, useStoredValue } from "@/lib/storage";

/**
 * Asks for the e-mail and sends the customer to Mercado Pago.
 * The license keys are delivered to this e-mail, so on a new purchase it has to be typed twice.
 */
export function CheckoutForm({
  cartId,
  mode,
}: {
  cartId: string;
  /** "new" = first checkout of this cart; "resume" = the order already exists and is waiting for payment */
  mode: "new" | "resume";
}) {
  const savedEmail = useStoredValue(payerEmailStore);
  const [typedEmail, setTypedEmail] = useState<string | null>(null);
  const [confirmation, setConfirmation] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  // What the customer typed wins; otherwise the e-mail saved on the previous attempt
  const email = typedEmail ?? savedEmail ?? "";
  const needsConfirmation = mode === "new";

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError(null);

    const clean = email.trim();
    if (!isValidEmail(clean)) {
      setError("Informe um e-mail válido. É nele que você recebe a chave da licença.");
      return;
    }
    if (needsConfirmation && confirmation.trim().toLowerCase() !== clean.toLowerCase()) {
      setError("Os e-mails não são iguais. Confira para não perder sua chave.");
      return;
    }

    setSubmitting(true);
    try {
      const result = await checkout(cartId, clean);
      payerEmailStore.set(clean);
      orderTokenStore.set(result.publicToken);
      // Leaves the site: the customer pays on Mercado Pago and is sent back to /checkout/*
      window.location.assign(result.checkoutUrl);
    } catch (e) {
      setError(messageOf(e));
      setSubmitting(false);
    }
  }

  const inputClass =
    "w-full rounded-lg border border-line bg-surface px-3 py-2 text-sm placeholder:text-muted/70 focus:border-accent";

  return (
    <form onSubmit={onSubmit} className="flex flex-col gap-3" noValidate>
      <div>
        <label htmlFor="email" className="mb-1 block text-sm font-medium">
          E-mail para receber a chave
        </label>
        <input
          id="email"
          type="email"
          autoComplete="email"
          inputMode="email"
          value={email}
          onChange={(event) => setTypedEmail(event.target.value)}
          placeholder="voce@exemplo.com"
          className={inputClass}
        />
      </div>

      {needsConfirmation && (
        <div>
          <label htmlFor="email-confirmation" className="mb-1 block text-sm font-medium">
            Confirme o e-mail
          </label>
          <input
            id="email-confirmation"
            type="email"
            autoComplete="off"
            inputMode="email"
            value={confirmation}
            onChange={(event) => setConfirmation(event.target.value)}
            className={inputClass}
          />
        </div>
      )}

      {error && (
        <p role="alert" className="text-sm text-danger">
          {error}
        </p>
      )}

      <button
        type="submit"
        disabled={submitting}
        className="rounded-lg bg-accent px-4 py-3 text-sm font-semibold text-white hover:brightness-110 disabled:cursor-wait disabled:opacity-60"
      >
        {submitting ? "Abrindo o Mercado Pago…" : mode === "new" ? "Pagar com Mercado Pago" : "Continuar pagamento"}
      </button>
    </form>
  );
}
