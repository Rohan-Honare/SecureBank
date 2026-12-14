import { useState } from 'react';
import { Card, PageHeader, Tabs } from '../../components/common/ui';
import AlertTable from '../../components/tables/AlertTable';
import useFetch from '../../hooks/useFetch';
import { listAlerts } from '../../services/fraudService';

export default function Alerts() {
  const [status, setStatus] = useState('');
  const [level, setLevel] = useState('');
  const [page, setPage] = useState(0);
  const query = useFetch(() => listAlerts({ status: status || undefined, level: level || undefined, page }), [status, level, page], 10000);
  return (
    <>
      <PageHeader title="Fraud alerts" subtitle="Select an alert to investigate">
        <select className="input !w-auto" aria-label="Risk level" value={level} onChange={(e) => { setLevel(e.target.value); setPage(0); }}>
          <option value="">All risk levels</option><option value="HIGH">High</option><option value="MEDIUM">Medium</option>
        </select>
      </PageHeader>
      <div className="mb-4"><Tabs value={status} onChange={(s) => { setStatus(s); setPage(0); }}
        options={[['', 'All'], ['NEW', 'New'], ['UNDER_REVIEW', 'Under review'], ['ESCALATED', 'Escalated'], ['APPROVED', 'Approved'], ['REJECTED', 'Rejected']]} /></div>
      <Card><AlertTable query={query} page={page} onPage={setPage} /></Card>
    </>
  );
}
