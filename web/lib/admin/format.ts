// Dates of the painel are always shown in the store's time zone (same as the store-service filters).
const STORE_TIME_ZONE = "America/Sao_Paulo";

const dateTime = new Intl.DateTimeFormat("pt-BR", {
  dateStyle: "short",
  timeStyle: "short",
  timeZone: STORE_TIME_ZONE,
});

export const formatDateTime = (iso: string | null): string => (iso ? dateTime.format(new Date(iso)) : "—");

/** "AutoCAD 2026 Pro" -> "autocad-2026-pro" (same rule as the store-service validation). */
export function slugify(text: string): string {
  return text
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 100)
    .replace(/-+$/, "");
}

/** "1.299,90" / "1299.90" / "299,9" -> 299.9; null when it is not a valid amount (max 2 decimals). */
export function parsePrice(input: string): number | null {
  let value = input.trim().replace(/^R\$\s*/i, "").replace(/\s/g, "");
  if (value.includes(",")) value = value.replace(/\./g, "").replace(",", ".");
  if (!/^\d+(\.\d{1,2})?$/.test(value)) return null;
  const amount = Number(value);
  return Number.isFinite(amount) ? amount : null;
}

/** 299.9 -> "299,90" (value of the price input). */
export const priceInput = (value: number): string => value.toFixed(2).replace(".", ",");
