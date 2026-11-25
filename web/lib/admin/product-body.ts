/** Only the fields store-service accepts; store-service validates them (Bean Validation). */
export function productBody(input: Record<string, unknown>) {
  const text = (value: unknown) => (typeof value === "string" ? value : null);
  return {
    slug: text(input.slug),
    name: text(input.name),
    description: text(input.description),
    price: typeof input.price === "number" || typeof input.price === "string" ? input.price : null,
    imageUrl: text(input.imageUrl),
  };
}
