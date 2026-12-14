import { useState } from 'react';
import { Badge, Button, Card, PageHeader } from '../../components/common/ui';
import { Input, PasswordInput, Select } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import DataTable from '../../components/tables/DataTable';
import { useAuth } from '../../context/AuthContext';
import useFetch from '../../hooks/useFetch';
import admin from '../../services/adminService';
import { label } from '../../utils/format';

const ROLES = ['CUSTOMER', 'ADMIN', 'FRAUD_ANALYST'].map((r) => [r, label(r)]);
const blank = { fullName: '', email: '', phone: '', password: '', role: 'FRAUD_ANALYST' };

export default function Users() {
  const { user: me } = useAuth();
  const [page, setPage] = useState(0);
  const query = useFetch(() => admin.users({ page, size: 10 }), [page]);
  const [modal, setModal] = useState({ type: null });
  const [form, setForm] = useState(blank);
  const [value, setValue] = useState('');
  const open = (type, target) => { setModal({ type, target }); setForm(blank); setValue(type === 'role' ? target.roles[0] : ''); };
  const common = (type) => ({ open: modal.type === type, onClose: () => setModal({ type: null }) });
  const run = async (action) => { await action(); query.reload(); };
  const field = (name) => ({ required: true, value: form[name], onChange: (e) => setForm({ ...form, [name]: e.target.value }) });

  const columns = [
    { key: 'fullName', label: 'Name' }, { key: 'email', label: 'Email' },
    { key: 'roles', label: 'Role', render: (u) => u.roles.map(label).join(', ') },
    { key: 'active', label: 'Status', render: (u) => <Badge value={u.active ? 'ACTIVE' : 'BLOCKED'} /> },
    { key: 'actions', label: 'Actions', render: (u) => u.id !== me.id && (
      <div className="flex gap-2">
        <Button variant="secondary" onClick={() => open('active', u)}>{u.active ? 'Deactivate' : 'Activate'}</Button>
        <Button variant="secondary" onClick={() => open('role', u)}>Role</Button>
        {u.roles.includes('CUSTOMER') && <Button variant="secondary" onClick={() => open('limit', u)}>Limit</Button>}
      </div>) },
  ];

  return (
    <>
      <PageHeader title="Users & roles" subtitle="Customers and staff"><Button onClick={() => open('staff')}>Add staff member</Button></PageHeader>
      <Card><DataTable columns={columns} rows={query.data?.items} loading={query.loading} error={query.error} onRetry={query.reload} page={page} totalPages={query.data?.totalPages} onPage={setPage} /></Card>
      <FormModal {...common('staff')} title="Add staff member" success="Staff member created" onSubmit={() => run(() => admin.createStaff(form))}>
        <Input label="Full name" {...field('fullName')} />
        <Input label="Email" type="email" {...field('email')} />
        <Input label="Phone" pattern="\d{10}" {...field('phone')} />
        <PasswordInput label="Temporary password" {...field('password')} />
        <Select label="Role" options={ROLES.slice(1)} {...field('role')} />
      </FormModal>
      <FormModal {...common('active')} title="Confirm" danger={modal.target?.active} submitText="Confirm" success="Status updated" onSubmit={() => run(() => admin.setActive(modal.target.id, !modal.target.active))}>
        <p className="text-sm">{modal.target?.active ? 'Deactivate' : 'Activate'} {modal.target?.fullName}?</p>
      </FormModal>
      <FormModal {...common('role')} title={`Role of ${modal.target?.fullName}`} success="Role updated" onSubmit={() => run(() => admin.setRole(modal.target.id, value))}>
        <Select label="Role" options={ROLES} value={value} onChange={(e) => setValue(e.target.value)} />
      </FormModal>
      <FormModal {...common('limit')} title={`Daily limit of ${modal.target?.fullName}`} success="Limit updated" onSubmit={() => run(() => admin.setLimit(modal.target.id, value || null))}>
        <Input label="Daily limit in INR (empty uses the default)" type="number" min="1" step="0.01" value={value} onChange={(e) => setValue(e.target.value)} />
      </FormModal>
    </>
  );
}
