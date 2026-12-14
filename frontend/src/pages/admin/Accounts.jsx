import { useState } from 'react';
import { Badge, Button, Card, PageHeader } from '../../components/common/ui';
import { Input, Select } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import DataTable from '../../components/tables/DataTable';
import useFetch from '../../hooks/useFetch';
import admin from '../../services/adminService';
import { label, money, newKey } from '../../utils/format';

export default function Accounts() {
  const [page, setPage] = useState(0);
  const query = useFetch(() => admin.accounts({ page, size: 10 }), [page]);
  const [modal, setModal] = useState({ type: null });
  const [form, setForm] = useState({ amount: '', description: '' });
  const [status, setStatus] = useState('ACTIVE');
  const open = (type, target) => { setModal({ type, target, key: newKey() }); setForm({ amount: '', description: '' }); setStatus(target.status); };
  const common = (type) => ({ open: modal.type === type, onClose: () => setModal({ type: null }) });
  const run = async (action) => { await action(); query.reload(); };

  const columns = [
    { key: 'accountNumber', label: 'Account' }, { key: 'ownerName', label: 'Owner' },
    { key: 'type', label: 'Type', render: (a) => label(a.type) },
    { key: 'balance', label: 'Balance', render: (a) => money(a.balance) },
    { key: 'status', label: 'Status', render: (a) => <Badge value={a.status} /> },
    { key: 'actions', label: 'Actions', render: (a) => a.status !== 'CLOSED' && (
      <div className="flex gap-2">
        <Button variant="secondary" disabled={a.status !== 'ACTIVE'} onClick={() => open('deposits', a)}>Deposit</Button>
        <Button variant="secondary" disabled={a.status !== 'ACTIVE'} onClick={() => open('withdrawals', a)}>Withdraw</Button>
        <Button variant="secondary" onClick={() => open('status', a)}>Status</Button>
      </div>) },
  ];
  const teller = (kind, title) => (
    <FormModal {...common(kind)} title={`${title}: ${modal.target?.accountNumber}`} submitText={title} success={`${title} recorded`}
      onSubmit={() => run(() => admin.teller(modal.target.id, kind, form, modal.key))}>
      <Input label="Amount (INR)" type="number" min="1" step="0.01" required value={form.amount} onChange={(e) => setForm({ ...form, amount: e.target.value })} />
      <Input label="Description" maxLength={255} value={form.description} onChange={(e) => setForm({ ...form, description: e.target.value })} />
    </FormModal>
  );

  return (
    <>
      <PageHeader title="Account management" subtitle="Status changes and teller operations are audited" />
      <Card><DataTable columns={columns} rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload} page={page} totalPages={query.data?.totalPages} onPage={setPage} /></Card>
      {teller('deposits', 'Deposit')}
      {teller('withdrawals', 'Withdraw')}
      <FormModal {...common('status')} title={`Status of ${modal.target?.accountNumber}`} success="Status updated" onSubmit={() => run(() => admin.setAccountStatus(modal.target.id, status))}>
        <Select label="Status" value={status} onChange={(e) => setStatus(e.target.value)} options={[['ACTIVE', 'Active'], ['BLOCKED', 'Blocked'], ['CLOSED', 'Closed (permanent)']]} />
      </FormModal>
    </>
  );
}
