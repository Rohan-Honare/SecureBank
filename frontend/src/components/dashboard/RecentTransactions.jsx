import { dateTime, money } from '../../utils/format';
import { Badge } from '../common/ui';
import DataTable from '../tables/DataTable';

export const transactionColumns = [
  { key: 'createdAt', label: 'Date', sortable: true, render: (t) => dateTime(t.createdAt) },
  { key: 'reference', label: 'Reference', render: (t) => <span className="font-mono text-xs">{t.reference}</span> },
  { key: 'description', label: 'Description', render: (t) => t.description || '-' },
  { key: 'amount', label: 'Amount', sortable: true, render: (t) => (
    <span className={`font-semibold ${t.direction === 'IN' ? 'text-emerald-600' : ''}`}>{t.direction === 'IN' ? '+' : t.direction === 'OUT' ? '−' : ''}{money(t.amount)}</span>) },
  { key: 'status', label: 'Status', sortable: true, render: (t) => <Badge value={t.status} /> },
];

export default function RecentTransactions({ query, onSelect }) {
  return <DataTable columns={transactionColumns} rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload}
    rowKey="reference" onRowClick={onSelect} empty="No transactions yet" />;
}
