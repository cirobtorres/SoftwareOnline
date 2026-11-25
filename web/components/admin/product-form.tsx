"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { adminFetch, AdminApiError } from "@/lib/admin/client";
import { parsePrice, priceInput, slugify } from "@/lib/admin/format";
import type { AdminProduct, ProductInput } from "@/lib/admin/types";
import { FormError } from "./form-message";
import { inputClass, labelClass, linkClass, primaryButtonClass } from "./ui";

type Field = "slug" | "name" | "description" | "price" | "imageUrl";
type Errors = Partial<Record<Field, string>>;

const SLUG = /^[a-z0-9]+(?:-[a-z0-9]+)*$/;

/** Create (no `product`) or edit. Same rules as store-service; its answer still wins. */
export function ProductForm({ product }: { product?: AdminProduct }) {
  const router = useRouter();
  const editing = Boolean(product);

  const [name, setName] = useState(product?.name ?? "");
  const [slug, setSlug] = useState(product?.slug ?? "");
  // While creating, the slug follows the name until the user edits it
  const [slugTouched, setSlugTouched] = useState(editing);
  const [price, setPrice] = useState(product ? priceInput(product.price) : "");
  const [description, setDescription] = useState(product?.description ?? "");
  const [imageUrl, setImageUrl] = useState(product?.imageUrl ?? "");

  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  function validate(): { input: ProductInput | null; errors: Errors } {
    const found: Errors = {};
    const amount = parsePrice(price);

    if (!name.trim()) found.name = "Informe o nome.";
    else if (name.trim().length > 256) found.name = "O nome pode ter no máximo 256 caracteres.";

    if (!slug) found.slug = "Informe o slug.";
    else if (slug.length > 100) found.slug = "O slug pode ter no máximo 100 caracteres.";
    else if (!SLUG.test(slug)) found.slug = "Use só letras minúsculas, números e hífens (ex.: autocad-2026).";

    if (!price.trim()) found.price = "Informe o preço.";
    else if (amount === null) found.price = "Preço inválido. Use até 2 casas decimais (ex.: 299,90).";
    else if (amount <= 0) found.price = "O preço deve ser maior que zero.";

    if (description.length > 2000) found.description = "A descrição pode ter no máximo 2000 caracteres.";

    const url = imageUrl.trim();
    if (url && !/^https?:\/\/\S+$/.test(url)) found.imageUrl = "Informe uma URL começando com http:// ou https://.";
    else if (url.length > 500) found.imageUrl = "A URL da imagem pode ter no máximo 500 caracteres.";

    if (Object.keys(found).length > 0 || amount === null) return { input: null, errors: found };
    return {
      input: {
        name: name.trim(),
        slug,
        price: amount,
        description: description.trim() || null,
        imageUrl: url || null,
      },
      errors: {},
    };
  }

  async function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setFormError(null);
    const { input, errors: found } = validate();
    setErrors(found);
    if (!input) {
      setFormError("Confira os campos destacados.");
      return;
    }

    setSubmitting(true);
    try {
      await adminFetch<AdminProduct>(editing ? `/api/admin/products/${product!.id}` : "/api/admin/products", {
        method: editing ? "PUT" : "POST",
        body: input,
      });
      router.push("/admin/produtos");
      router.refresh();
    } catch (e) {
      if (e instanceof AdminApiError) {
        if (e.status === 409) setErrors({ slug: e.message });
        else if (Object.keys(e.fields).length > 0) setErrors(e.fields as Errors);
        setFormError(e.status === 404 ? "Este produto não existe mais." : e.message);
      } else {
        setFormError("Algo deu errado. Tente novamente.");
      }
      setSubmitting(false);
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="flex max-w-2xl flex-col gap-4 rounded-xl border border-line bg-surface p-6">
      <TextField
        id="name"
        label="Nome"
        value={name}
        error={errors.name}
        maxLength={256}
        onChange={(value) => {
          setName(value);
          if (!slugTouched) setSlug(slugify(value));
        }}
      />

      <TextField
        id="slug"
        label="Slug"
        hint="Identificador único do produto: letras minúsculas, números e hífens."
        value={slug}
        error={errors.slug}
        maxLength={100}
        onChange={(value) => {
          setSlugTouched(true);
          setSlug(value.toLowerCase().replace(/\s+/g, "-"));
        }}
      />

      <TextField
        id="price"
        label="Preço (R$)"
        value={price}
        error={errors.price}
        inputMode="decimal"
        placeholder="299,90"
        onChange={setPrice}
        className="max-w-48"
      />

      <div>
        <label htmlFor="description" className={labelClass}>
          Descrição <span className="font-normal text-muted">(opcional)</span>
        </label>
        <textarea
          id="description"
          rows={4}
          maxLength={2000}
          value={description}
          onChange={(event) => setDescription(event.target.value)}
          aria-invalid={Boolean(errors.description)}
          aria-describedby={errors.description ? "description-error" : undefined}
          className={`${inputClass} aria-invalid:border-danger`}
        />
        <FieldError id="description-error" message={errors.description} />
      </div>

      <TextField
        id="imageUrl"
        label="URL da imagem (opcional)"
        value={imageUrl}
        error={errors.imageUrl}
        maxLength={500}
        type="url"
        placeholder="https://"
        onChange={setImageUrl}
      />

      <FormError message={formError} />

      <div className="flex flex-wrap items-center gap-4">
        <button type="submit" disabled={submitting} className={primaryButtonClass}>
          {submitting ? "Salvando…" : editing ? "Salvar alterações" : "Cadastrar produto"}
        </button>
        <Link href="/admin/produtos" className={linkClass}>
          Cancelar
        </Link>
      </div>
    </form>
  );
}

function TextField({
  id,
  label,
  value,
  onChange,
  error,
  hint,
  className = "",
  ...input
}: {
  id: string;
  label: string;
  value: string;
  onChange: (value: string) => void;
  error?: string;
  hint?: string;
  className?: string;
  maxLength?: number;
  type?: string;
  placeholder?: string;
  inputMode?: "decimal" | "text";
}) {
  const describedBy = [hint && `${id}-hint`, error && `${id}-error`].filter(Boolean).join(" ") || undefined;
  return (
    <div>
      <label htmlFor={id} className={labelClass}>
        {label}
      </label>
      <input
        id={id}
        value={value}
        onChange={(event) => onChange(event.target.value)}
        aria-invalid={Boolean(error)}
        aria-describedby={describedBy}
        className={`${inputClass} aria-invalid:border-danger ${className}`}
        {...input}
      />
      {hint && (
        <p id={`${id}-hint`} className="mt-1 text-xs text-muted">
          {hint}
        </p>
      )}
      <FieldError id={`${id}-error`} message={error} />
    </div>
  );
}

function FieldError({ id, message }: { id: string; message?: string }) {
  if (!message) return null;
  return (
    <p id={id} className="mt-1 text-xs text-danger">
      {message}
    </p>
  );
}
