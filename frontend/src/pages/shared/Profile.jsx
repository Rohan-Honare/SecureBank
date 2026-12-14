import { useState } from 'react';
import { Async, Badge, Button, Card, PageHeader, Tabs } from '../../components/common/ui';
import { Input, PasswordInput } from '../../components/forms/fields';
import PasswordStrength from '../../components/forms/PasswordStrength';
import DataTable from '../../components/tables/DataTable';
import { useAuth } from '../../context/AuthContext';
import { useNotifications } from '../../context/NotificationContext';
import useFetch from '../../hooks/useFetch';
import { errorMessage } from '../../services/api';
import { changePassword, loginHistory, updateProfile } from '../../services/authService';
import { dateTime } from '../../utils/format';
import { strongPassword } from '../../utils/validators';

function History() {
  const query = useFetch(loginHistory);
  return (
    <Async query={query}>{(rows) => (
      <DataTable rows={rows} rowKey="at" columns={[
        { key: 'at', label: 'Time', render: (r) => dateTime(r.at) },
        { key: 'success', label: 'Result', render: (r) => <Badge value={r.success ? 'SUCCESS' : 'FAILED'} /> },
        { key: 'ipAddress', label: 'IP address' },
        { key: 'userAgent', label: 'Device', render: (r) => <span className="block max-w-xs truncate" title={r.userAgent}>{r.userAgent}</span> },
      ]} />
    )}</Async>
  );
}

export default function Profile() {
  const { user, setUser } = useAuth();
  const { toast } = useNotifications();
  const [tab, setTab] = useState('profile');
  const [form, setForm] = useState({ fullName: user.fullName, phone: user.phone, address: user.address || '' });
  const [passwords, setPasswords] = useState({ currentPassword: '', newPassword: '' });
  const save = (action, message) => async (e) => {
    e.preventDefault();
    try { setUser(await action()); toast(message); } catch (error) { toast(errorMessage(error), 'error'); }
  };
  const field = (name) => ({ value: form[name], onChange: (e) => setForm({ ...form, [name]: e.target.value }) });

  return (
    <>
      <PageHeader title="Profile & security" subtitle={user.email}><Badge value={user.active ? 'ACTIVE' : 'BLOCKED'} /></PageHeader>
      <div className="mb-4"><Tabs value={tab} onChange={setTab} options={[['profile', 'Profile'], ['security', 'Password'], ['history', 'Login history']]} /></div>
      <Card className={tab === 'history' ? '' : 'max-w-lg'}>
        {tab === 'profile' && (
          <form className="space-y-3" onSubmit={save(() => updateProfile(form), 'Profile saved')}>
            <Input label="Full name" required {...field('fullName')} />
            <Input label="Phone" required pattern="\d{10}" {...field('phone')} />
            <Input label="Address" maxLength={255} {...field('address')} />
            <p className="text-sm text-slate-500">Member since {dateTime(user.createdAt)}</p>
            <Button type="submit">Save changes</Button>
          </form>
        )}
        {tab === 'security' && (
          <form className="space-y-3" onSubmit={save(async () => {
            const updated = await changePassword(passwords);
            setPasswords({ currentPassword: '', newPassword: '' });
            return updated;
          }, 'Password changed. Other devices were signed out.')}>
            <PasswordInput label="Current password" required value={passwords.currentPassword} onChange={(e) => setPasswords({ ...passwords, currentPassword: e.target.value })} />
            <PasswordInput label="New password" required value={passwords.newPassword} onChange={(e) => setPasswords({ ...passwords, newPassword: e.target.value })} />
            <PasswordStrength password={passwords.newPassword} />
            <Button type="submit" disabled={!strongPassword(passwords.newPassword)}>Change password</Button>
          </form>
        )}
        {tab === 'history' && <History />}
      </Card>
    </>
  );
}
