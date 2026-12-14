import { useEffect, useState } from 'react';
import { Async, Button, Card, PageHeader } from '../../components/common/ui';
import { Input, Select } from '../../components/forms/fields';
import { useNotifications } from '../../context/NotificationContext';
import useFetch from '../../hooks/useFetch';
import { errorMessage } from '../../services/api';
import admin from '../../services/adminService';

const LOCKED = ['ACCOUNT_STATUS', 'INSUFFICIENT_BALANCE'];
const FIELDS = [['thresholdAmount', 'Amount (INR)'], ['thresholdCount', 'Count'], ['windowMinutes', 'Window (minutes)']];

function useSave() {
  const { toast } = useNotifications();
  return async (e, action, message) => {
    e.preventDefault();
    try { await action(); toast(message); } catch (error) { toast(errorMessage(error), 'error'); }
  };
}

function RuleCard({ rule }) {
  const [form, setForm] = useState(rule);
  const save = useSave();
  const locked = LOCKED.includes(rule.code);
  const set = (name) => (e) => setForm({ ...form, [name]: e.target.value });
  return (
    <Card>
      <form className="space-y-3" onSubmit={(e) => save(e, () => admin.updateRule(rule.id, form), `${rule.name} saved`)}>
        <div className="flex justify-between gap-2"><h3 className="font-bold">{rule.name}</h3><span className="text-xs text-slate-500">{rule.type}</span></div>
        {locked ? <p className="text-sm text-slate-500">Always enforced. This protects money and cannot be changed.</p> : (
          <>
            {rule.type === 'SCORED' && <Input label="Risk points" type="number" min="0" max="100" required value={form.weight} onChange={set('weight')} />}
            {FIELDS.filter(([key]) => rule[key] != null).map(([key, text]) => <Input key={key} label={text} type="number" min="1" step={key === 'thresholdAmount' ? '0.01' : '1'} required value={form[key]} onChange={set(key)} />)}
            <label className="flex items-center gap-2 text-sm"><input type="checkbox" checked={form.enabled} onChange={(e) => setForm({ ...form, enabled: e.target.checked })} />Enabled</label>
            <Button type="submit">Save rule</Button>
          </>
        )}
      </form>
    </Card>
  );
}

function RiskSettings({ initial }) {
  const [form, setForm] = useState(initial);
  const save = useSave();
  useEffect(() => setForm(initial), [initial]);
  const set = (name) => (e) => setForm({ ...form, [name]: e.target.value });
  return (
    <Card className="mb-4">
      <form className="grid items-end gap-3 sm:grid-cols-4" onSubmit={(e) => save(e, () => admin.updateSettings(form), 'Risk settings saved')}>
        <Input label="Medium risk from score" type="number" min="1" max="100" required value={form.mediumMinScore} onChange={set('mediumMinScore')} />
        <Input label="High risk from score" type="number" min="1" max="100" required value={form.highMinScore} onChange={set('highMinScore')} />
        <Select label="Medium risk action" value={form.mediumPolicy} onChange={set('mediumPolicy')} options={[['MANUAL_REVIEW', 'Analyst review'], ['CUSTOMER_VERIFY', 'Customer verifies']]} />
        <Button type="submit">Save thresholds</Button>
      </form>
    </Card>
  );
}

export default function FraudRules() {
  const rules = useFetch(admin.rules);
  const settings = useFetch(admin.settings);
  return (
    <>
      <PageHeader title="Fraud rules" subtitle="Changes apply to the next transfer processed" />
      <Async query={settings}>{(s) => <RiskSettings initial={s} />}</Async>
      <Async query={rules}>{(list) => <div className="grid gap-4 md:grid-cols-2 xl:grid-cols-3">{list.map((r) => <RuleCard key={r.id} rule={r} />)}</div>}</Async>
    </>
  );
}
