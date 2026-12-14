import { motion } from 'framer-motion';
import { useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { Async, Badge, Button, Card, PageHeader } from '../../components/common/ui';
import { Field } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import { useNotifications } from '../../context/NotificationContext';
import useFetch from '../../hooks/useFetch';
import { errorMessage } from '../../services/api';
import { addNote, decide, getAlert, setAlertStatus } from '../../services/fraudService';
import { dateTime, label, money } from '../../utils/format';

const Info = ({ title, rows }) => (
  <Card>
    <h2 className="mb-2 font-semibold">{title}</h2>
    <dl className="space-y-1 text-sm">{rows.map(([k, v]) => <div key={k} className="flex justify-between gap-3"><dt className="text-slate-500">{k}</dt><dd className="break-all text-right font-medium">{v}</dd></div>)}</dl>
  </Card>
);

export default function Investigation() {
  const { id } = useParams();
  const query = useFetch(() => getAlert(id), [id], 10000);
  const [note, setNote] = useState('');
  const [action, setAction] = useState(null);
  const { toast } = useNotifications();
  const run = async (task, message) => {
    try { await task(); setNote(''); query.reload(true); if (message) toast(message); } catch (e) { toast(errorMessage(e), 'error'); }
  };

  return (
    <Async query={query} rows={6}>{({ alert, customer, transaction: t, sourceBalance, sourceStatus, hits, history }) => {
      const open = ['NEW', 'UNDER_REVIEW', 'ESCALATED'].includes(alert.status);
      const color = alert.riskLevel === 'HIGH' ? '#ef4444' : '#f59e0b';
      return (
        <>
          <PageHeader title={`Alert #${alert.id}`} subtitle={alert.reference}>
            <Badge value={alert.status} /><Link className="btn btn-secondary" to="/analyst/alerts">Back to alerts</Link>
          </PageHeader>
          <div className="grid gap-4 lg:grid-cols-3">
            <Card className="text-center">
              <h2 className="font-semibold">Risk score</h2>
              <div className="relative mx-auto mt-2 h-36 w-36" role="img" aria-label={`Risk score ${alert.riskScore} of 100`}>
                <svg viewBox="0 0 36 36" className="-rotate-90">
                  <circle cx="18" cy="18" r="15.9" fill="none" strokeWidth="3" className="stroke-slate-200 dark:stroke-white/10" />
                  <motion.circle cx="18" cy="18" r="15.9" fill="none" stroke={color} strokeWidth="3" strokeLinecap="round"
                    initial={{ strokeDasharray: '0 100' }} animate={{ strokeDasharray: `${alert.riskScore} 100` }} />
                </svg>
                <span className="absolute inset-0 flex items-center justify-center text-3xl font-bold">{alert.riskScore}</span>
              </div>
              <Badge value={alert.riskLevel} />
            </Card>
            <Info title="Customer" rows={[['Name', customer.fullName], ['Email', customer.email], ['Phone', customer.phone], ['Customer since', dateTime(customer.customerSince)]]} />
            <Info title="Transaction" rows={[['Amount', money(t.amount)], ['From', t.fromAccount], ['To', t.toAccount], ['Status', label(t.status)], ['Requested', dateTime(t.createdAt)],
              ['Source balance', money(sourceBalance)], ['Source status', label(sourceStatus)], ['Description', t.description || '-']]} />
          </div>
          <div className="mt-4 grid gap-4 lg:grid-cols-2">
            <Card>
              <h2 className="mb-2 font-semibold">Triggered rules</h2>
              <ul className="space-y-2 text-sm">{hits.map((h) => <li key={h.code} className="flex justify-between gap-3 rounded-lg bg-slate-100 p-3 dark:bg-white/5"><span><b>{h.name}</b><br />{h.detail}</span><b>+{h.points}</b></li>)}</ul>
            </Card>
            <Card>
              <h2 className="mb-2 font-semibold">Investigation history</h2>
              {history.length === 0 && <p className="text-sm text-slate-500">No actions yet</p>}
              <ol className="space-y-2 border-l-2 border-slate-200 pl-4 text-sm dark:border-white/10">
                {history.map((h, i) => <li key={i}><b>{label(h.action)}</b> by {h.analyst}: {label(h.fromStatus)} → {label(h.toStatus)}<br />{h.note}<span className="block text-xs text-slate-500">{dateTime(h.at)}</span></li>)}
              </ol>
            </Card>
          </div>
          <Card className="mt-4">
            <Field label="Investigation note"><textarea className="input" rows={3} maxLength={1000} value={note} onChange={(e) => setNote(e.target.value)} /></Field>
            <div className="mt-3 flex flex-wrap gap-2">
              <Button variant="secondary" disabled={!note.trim()} onClick={() => run(() => addNote(id, note), 'Note added')}>Add note</Button>
              {open && <Button variant="secondary" disabled={alert.status === 'UNDER_REVIEW'} onClick={() => run(() => setAlertStatus(id, 'UNDER_REVIEW', note), 'Marked under review')}>Start review</Button>}
              {open && <Button variant="secondary" disabled={alert.status === 'ESCALATED'} onClick={() => run(() => setAlertStatus(id, 'ESCALATED', note), 'Escalated')}>Escalate</Button>}
              {open && <Button onClick={() => setAction('approve')}>Approve</Button>}
              {open && <Button variant="danger" onClick={() => setAction('reject')}>Reject</Button>}
            </div>
          </Card>
          <FormModal open={Boolean(action)} title={`${label(action)} this transfer?`} danger={action === 'reject'} submitText={label(action)}
            success={action === 'approve' ? 'Approved and queued' : 'Rejected'} onClose={() => setAction(null)}
            onSubmit={async () => { await decide(id, action, note); setNote(''); query.reload(true); }}>
            <p className="text-sm">{action === 'approve' ? `${money(t.amount)} will be sent after balance and account checks.` : 'No money will move.'}</p>
          </FormModal>
        </>
      );
    }}</Async>
  );
}
