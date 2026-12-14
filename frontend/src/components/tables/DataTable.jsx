import { ArrowDown, ArrowUp, ArrowUpDown } from 'lucide-react';
import { Button, EmptyState, ErrorState, Skeleton } from '../common/ui';

/** Server-driven table. sort is "field,asc|desc". */
export default function DataTable({ columns, rows, loading, error, onRetry, sort, onSort, page, totalPages, onPage, onRowClick, empty, rowKey = 'id' }) {
  if (error) return <ErrorState message={error} onRetry={onRetry} />;
  if (loading && !rows) return <Skeleton rows={5} />;
  if (!rows?.length) return <EmptyState text={empty} />;
  const [field, direction] = (sort || '').split(',');
  return (
    <div>
      <div className="overflow-x-auto">
        <table className="w-full min-w-[640px] text-left text-sm">
          <thead className="text-xs uppercase text-slate-500">
            <tr>
              {columns.map((c) => (
                <th key={c.key} className="px-3 py-2" aria-sort={field === c.key ? (direction === 'asc' ? 'ascending' : 'descending') : undefined}>
                  {c.sortable && onSort ? (
                    <button className="inline-flex items-center gap-1 uppercase" onClick={() => onSort(`${c.key},${field === c.key && direction === 'desc' ? 'asc' : 'desc'}`)}>
                      {c.label}{field !== c.key ? <ArrowUpDown size={12} /> : direction === 'asc' ? <ArrowUp size={12} /> : <ArrowDown size={12} />}
                    </button>
                  ) : c.label}
                </th>
              ))}
            </tr>
          </thead>
          <tbody className="divide-y divide-slate-200 dark:divide-white/10">
            {rows.map((row) => (
              <tr key={row[rowKey]} tabIndex={onRowClick ? 0 : undefined} onClick={onRowClick && (() => onRowClick(row))}
                onKeyDown={onRowClick && ((e) => e.key === 'Enter' && onRowClick(row))}
                className={onRowClick ? 'cursor-pointer hover:bg-slate-100 dark:hover:bg-white/5' : ''}>
                {columns.map((c) => <td key={c.key} className="px-3 py-3">{c.render ? c.render(row) : row[c.key]}</td>)}
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {totalPages > 1 && (
        <nav className="mt-4 flex items-center justify-end gap-3 text-sm" aria-label="Pagination">
          <Button variant="secondary" disabled={page === 0} onClick={() => onPage(page - 1)}>Previous</Button>
          <span>Page {page + 1} of {totalPages}</span>
          <Button variant="secondary" disabled={page + 1 >= totalPages} onClick={() => onPage(page + 1)}>Next</Button>
        </nav>
      )}
    </div>
  );
}
