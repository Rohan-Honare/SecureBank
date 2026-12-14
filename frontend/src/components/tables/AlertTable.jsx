import { useNavigate } from 'react-router-dom';
import { label, money } from '../../utils/format';
import { Badge, Button } from '../common/ui';
import DataTable from './DataTable';

export default function AlertTable({ query, page, onPage }) {
  const navigate = useNavigate();
  const open = (a) => navigate(`/analyst/alerts/${a.id}`);
  return (
    <DataTable rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload} onRowClick={open}
      page={page} totalPages={onPage ? query.data?.totalPages : 0} onPage={onPage} empty="No alerts" columns={[
        { key: 'reference', label: 'Transaction ID', render: (a) => <span className="font-mono text-xs">{a.reference}</span> },
        { key: 'customerName', label: 'Customer' },
        { key: 'amount', label: 'Amount', render: (a) => money(a.amount) },
        { key: 'riskScore', label: 'Risk', render: (a) => <span className="flex items-center gap-2"><b>{a.riskScore}</b><Badge value={a.riskLevel} /></span> },
        { key: 'rules', label: 'Triggered rules', render: (a) => <span className="text-xs">{a.rules.map(label).join(', ')}</span> },
        { key: 'status', label: 'Status', render: (a) => <Badge value={a.status} /> },
        { key: 'actions', label: 'Actions', render: (a) => <Button variant="secondary" onClick={() => open(a)}>Investigate</Button> },
      ]} />
  );
}
