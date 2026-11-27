import { useEffect, useMemo, useState } from 'react';
import { ArrowRight, ArrowLeft } from 'lucide-react';

export const PAGE_SIZE = 10;

export function paginateItems(items = [], page = 1, pageSize = PAGE_SIZE) {
  const safeSize = Number.isFinite(pageSize) && pageSize > 0 ? pageSize : PAGE_SIZE;
  const totalPages = Math.max(1, Math.ceil(items.length / safeSize));
  const safePage = Math.min(Math.max(1, Number(page) || 1), totalPages);
  const start = (safePage - 1) * safeSize;
  return items.slice(start, start + safeSize);
}

export function usePagination(items = [], resetKey, pageSize = PAGE_SIZE) {
  const [page, setPage] = useState(1);
  const count = Array.isArray(items) ? items.length : 0;
  const totalPages = Math.max(1, Math.ceil(count / pageSize));

  useEffect(() => { setPage(1); }, [resetKey]);
  useEffect(() => { setPage((current) => Math.min(Math.max(1, current), totalPages)); }, [totalPages]);

  const pagedItems = useMemo(() => paginateItems(items, page, pageSize), [items, page, pageSize]);
  return { page, setPage, pagedItems, pageSize, totalPages };
}

export default function Pagination({ totalCount, count, totalItems, page = 1, currentPage, onPageChange, pageSize = PAGE_SIZE }) {
  const resolvedCount = Number(totalCount ?? totalItems ?? count ?? 0);
  const resolvedPage = Number(currentPage ?? page ?? 1);
  const safeCount = Number.isFinite(resolvedCount) && resolvedCount > 0 ? resolvedCount : 0;
  const totalPages = Math.ceil(safeCount / pageSize);

  if (safeCount <= pageSize) return null;

  const safePage = Math.min(Math.max(1, resolvedPage), totalPages);
  const start = (safePage - 1) * pageSize + 1;
  const end = Math.min(safePage * pageSize, safeCount);

  return (
    <nav className="pagination" aria-label="Pagination">
      <button type="button" className="button button-quiet" aria-label="Previous" disabled={safePage <= 1} onClick={() => onPageChange?.(safePage - 1)}>
        <ArrowLeft size={15} />Previous
      </button>
      <span>{start}–{end} of {safeCount}</span>
      <button type="button" className="button button-quiet" aria-label="Next" disabled={safePage >= totalPages} onClick={() => onPageChange?.(safePage + 1)}>
        Next<ArrowRight size={15} />
      </button>
    </nav>
  );
}
