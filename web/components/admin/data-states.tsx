import type { AdminApiError } from "@/lib/admin/client";
import { secondaryButtonClass } from "./ui";

export function LoadingBlock({ label, rows = 5 }: { label: string; rows?: number }) {
  return (
    <div aria-busy="true" aria-label={label} className="flex flex-col gap-2 p-4">
      {Array.from({ length: rows }, (_, index) => (
        <div key={index} className="h-9 rounded-lg bg-background motion-safe:animate-pulse" />
      ))}
    </div>
  );
}

export function EmptyBlock({ title, children }: { title: string; children?: React.ReactNode }) {
  return (
    <div className="p-8 text-center">
      <p className="font-semibold">{title}</p>
      {children && <div className="mt-1 text-sm text-muted">{children}</div>}
    </div>
  );
}

export function ErrorBlock({ error, onRetry }: { error: AdminApiError; onRetry?: () => void }) {
  return (
    <div role="alert" className="flex flex-col items-center gap-3 p-8 text-center">
      <p className="text-sm text-danger">{error.message}</p>
      {onRetry && (
        <button type="button" onClick={onRetry} className={secondaryButtonClass}>
          Tentar de novo
        </button>
      )}
    </div>
  );
}
