import { secondaryButtonClass } from "./ui";

/** "Página 2 de 7 · 134 itens" + previous / next. `page` is zero-based. */
export function Pagination({
  page,
  totalPages,
  totalElements,
  onPage,
}: {
  page: number;
  totalPages: number;
  totalElements: number;
  onPage: (page: number) => void;
}) {
  if (totalElements === 0) return null;
  const last = Math.max(totalPages - 1, 0);

  return (
    <nav aria-label="Paginação" className="flex flex-wrap items-center justify-between gap-3 border-t border-line px-4 py-3 text-sm">
      <span className="text-muted">
        Página {Math.min(page, last) + 1} de {last + 1} · {totalElements} {totalElements === 1 ? "item" : "itens"}
      </span>
      <div className="flex gap-2">
        <button type="button" className={secondaryButtonClass} disabled={page <= 0} onClick={() => onPage(page - 1)}>
          Anterior
        </button>
        <button type="button" className={secondaryButtonClass} disabled={page >= last} onClick={() => onPage(page + 1)}>
          Próxima
        </button>
      </div>
    </nav>
  );
}
