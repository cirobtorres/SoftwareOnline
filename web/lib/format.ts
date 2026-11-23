const brl = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

export const formatBRL = (value: number): string => brl.format(value);

/** Short code the customer can quote (same as in the e-mail): first 8 characters of the public token. */
export const orderRef = (publicToken: string): string => publicToken.slice(0, 8).toUpperCase();

export const isValidEmail = (value: string): boolean => /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(value.trim());

/** Up to two letters for the product tile ("Windows 11 Pro" -> "WP"). */
export function initials(name: string): string {
  const words = name.split(/\s+/).filter((word) => /[\p{L}]/u.test(word));
  if (words.length === 0) return "?";
  if (words.length === 1) return words[0].slice(0, 2).toUpperCase();
  return (words[0][0] + words[words.length - 1][0]).toUpperCase();
}

/** Stable hue (0-359) per product, so the same product always gets the same tile color. */
export function hueOf(seed: string): number {
  let hash = 0;
  for (const char of seed) {
    hash = (hash * 31 + char.codePointAt(0)!) % 360;
  }
  return hash;
}
