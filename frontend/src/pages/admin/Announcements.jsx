import { useState } from 'react';
import { Button, Card, PageHeader } from '../../components/common/ui';
import { Field, Input } from '../../components/forms/fields';
import { useNotifications } from '../../context/NotificationContext';
import { errorMessage } from '../../services/api';
import admin from '../../services/adminService';

export default function Announcements() {
  const [form, setForm] = useState({ title: '', message: '' });
  const [busy, setBusy] = useState(false);
  const { toast } = useNotifications();
  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    try {
      const { recipients } = await admin.announce(form);
      toast(`Sent to ${recipients} customers`);
      setForm({ title: '', message: '' });
    } catch (error) {
      toast(errorMessage(error), 'error');
    } finally {
      setBusy(false);
    }
  };
  return (
    <>
      <PageHeader title="Announcements" subtitle="Notify every active customer" />
      <Card className="max-w-lg">
        <form onSubmit={submit} className="space-y-3">
          <Input label="Title" required maxLength={150} value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} />
          <Field label="Message"><textarea className="input" rows={4} required maxLength={500} value={form.message} onChange={(e) => setForm({ ...form, message: e.target.value })} /></Field>
          <Button type="submit" loading={busy}>Send announcement</Button>
        </form>
      </Card>
    </>
  );
}
