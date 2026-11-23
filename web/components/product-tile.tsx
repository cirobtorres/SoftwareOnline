import { hueOf, initials } from "@/lib/format";

/** Square with the product image, or a monogram (stable color per product) when there is none. */
export function ProductTile({
  name,
  slug,
  imageUrl,
  size = "lg",
}: {
  name: string;
  slug: string;
  imageUrl: string | null;
  size?: "sm" | "lg";
}) {
  const box = size === "lg" ? "h-16 w-16 text-xl" : "h-12 w-12 text-base";

  if (imageUrl) {
    return (
      // Plain <img>: product images may come from any host, so next/image would need a domain allow-list
      // eslint-disable-next-line @next/next/no-img-element
      <img src={imageUrl} alt="" className={`${box} rounded-lg border border-line object-cover`} />
    );
  }

  const hue = hueOf(slug);
  return (
    <div
      aria-hidden
      className={`${box} flex shrink-0 items-center justify-center rounded-lg font-bold`}
      style={{ backgroundColor: `hsl(${hue} 45% 91%)`, color: `hsl(${hue} 50% 26%)` }}
    >
      {initials(name)}
    </div>
  );
}
