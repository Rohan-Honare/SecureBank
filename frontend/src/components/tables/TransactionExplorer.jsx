import { Download } from 'lucide-react';
import { useState } from 'react';
import useDebounce from '../../hooks/useDebounce';
import useFetch from '../../hooks/useFetch';
import { label } from '../../utils/format';
import { Button, Card } from '../common/ui';
import { transactionColumns } from '../dashboard/RecentTransactions';
import TransactionModal from '../modals/TransactionModal';
import DataTable from './DataTable';

const options = (all, values) => [<option key="" value="">{all}</option>, ...values.map((v) => <option key={v} value={v}>{label(v)}</option>)];

/** Search, filters, sorting and paging shared by customers and admins. */
export default function TransactionExplorer({ fetcher, onExport }) {
  const [filters, setFilters] = useState({ q: '', type: '', status: '', from: '', to: '' });
  const [page, setPage] = useState(0);
  const [sort, setSort] = useState('createdAt,desc');
  const [selected, setSelected] = useState(null);
  const q = useDebounce(filters.q);
  const clean = Object.fromEntries(Object.entries({ ...filters, q }).filter(([, v]) => v));
  const query = useFetch(() => fetcher({ ...clean, page, sort, size: 10 }), [q, filters.type, filters.status, filters.from, filters.to, page, sort], 15000);
  const set = (name) => (e) => { setFilters({ ...filters, [name]: e.target.value }); setPage(0); };

  return (
    <Card>
      <div className="mb-4 flex flex-wrap gap-2">
        <input className="input !w-56" placeholder="Reference or description" aria-label="Search" value={filters.q} onChange={set('q')} />
        <select className="input !w-auto" aria-label="Type" value={filters.type} onChange={set('type')}>{options('All types', ['TRANSFER', 'DEPOSIT', 'WITHDRAWAL'])}</select>
        <select className="input !w-auto" aria-label="Status" value={filters.status} onChange={set('status')}>{options('All statuses', ['PENDING', 'PROCESSING', 'SUCCESS', 'FAILED', 'FLAGGED'])}</select>
        <input type="date" className="input !w-auto" aria-label="From date" value={filters.from} onChange={set('from')} />
        <input type="date" className="input !w-auto" aria-label="To date" value={filters.to} onChange={set('to')} />
        <Button variant="secondary" onClick={() => { setFilters({ q: '', type: '', status: '', from: '', to: '' }); setPage(0); }}>Clear</Button>
        {onExport && <Button variant="secondary" onClick={() => onExport(clean)}><Download size={16} />CSV</Button>}
      </div>
      <DataTable columns={transactionColumns} rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload}
        sort={sort} onSort={(s) => { setSort(s); setPage(0); }} page={page} totalPages={query.data?.totalPages} onPage={setPage}
        rowKey="reference" onRowClick={setSelected} empty="No matching transactions" />
      <TransactionModal transaction={selected} onClose={() => setSelected(null)} onChange={query.reload} />
    </Card>
  );
}
