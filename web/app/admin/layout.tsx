import type { Metadata } from "next";

// Whole /admin area: never indexed (the proxy also sends X-Robots-Tag on every /admin response).
// Outside the (public) group, so it does not get the store header, footer or cart.
export const metadata: Metadata = {
  title: "Admin | Software Online",
  robots: { index: false, follow: false, nocache: true, googleBot: { index: false, follow: false } },
};

export default function AdminLayout({ children }: { children: React.ReactNode }) {
  return children;
}
