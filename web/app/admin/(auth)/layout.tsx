// Public admin pages (login, forgot/reset password, e-mail validation): one centered card.
export default function AdminAuthLayout({ children }: { children: React.ReactNode }) {
  return (
    <main className="mx-auto flex w-full max-w-md flex-1 flex-col justify-center px-4 py-12">
      <p className="mb-6 text-center text-lg font-bold tracking-tight">
        Software Online <span className="font-medium text-muted">· Admin</span>
      </p>
      <div className="rounded-xl border border-line bg-surface p-6">{children}</div>
    </main>
  );
}
