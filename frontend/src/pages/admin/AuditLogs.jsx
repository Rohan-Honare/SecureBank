import { useState } from 'react';
import { Card, PageHeader } from '../../components/common/ui';
import DataTable from '../../components/tables/DataTable';
import useDebounce from '../../hooks/useDebounce';
import useFetch from '../../hooks/useFetch';
import admin from '../../services/adminService';
import { dateTime, label } from '../../utils/format';

const columns = [
  { key: 'at', label: 'Time', render: (a) => dateTime(a.at) },
  { key: 'userName', label: 'User', render: (a) => a.userName || '-' },
  { key: 'action', label: 'Action', render: (a) => label(a.action) },
  { key: 'entityType', label: 'Entity', render: (a) => `${label(a.entityType)} ${a.entityId ?? ''}` },
  { key: 'details', label: 'Details', render: (a) => <code className="text-xs">{a.details ? JSON.stringify(a.details) : '-'}</code> },
];

export default function AuditLogs() {
  const [action, setAction] = useState('');
  const [page, setPage] = useState(0);
  const search = useDebounce(action);
  const query = useFetch(() => admin.auditLogs({ action: search, page }), [search, page]);
  return (
    <>
      <PageHeader title="Audit logs" subtitle="Append-only activity trail" />
      <Card>
        <input className="input mb-4 max-w-xs" placeholder="Filter by action, e.g. LOGIN" aria-label="Filter by action" value={action} onChange={(e) => { setAction(e.target.value); setPage(0); }} />
        <DataTable columns={columns} rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload} page={page} totalPages={query.data?.totalPages} onPage={setPage} />
      </Card>
    </>
  );
}
