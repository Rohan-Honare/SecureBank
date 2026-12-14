import { useState } from 'react';
import { useNotifications } from '../../context/NotificationContext';
import { errorMessage } from '../../services/api';
import { verifyTransfer } from '../../services/transactionService';
import { dateTime, label, money } from '../../utils/format';
import { Badge, Button } from '../common/ui';
import { PasswordInput } from '../forms/fields';
import Modal from './Modal';

export function VerifyForm({ reference, onDone }) {
  const [password, setPassword] = useState('');
  const { toast } = useNotifications();
  return (
    <form className="space-y-3" onSubmit={async (e) => {
      e.preventDefault();
      try { onDone(await verifyTransfer(reference, password)); toast('Verified. Processing again.'); } catch (error) { toast(errorMessage(error), 'error'); }
    }}>
      <PasswordInput label="Confirm your password to release this transfer" value={password} onChange={(e) => setPassword(e.target.value)} required />
      <Button type="submit">Verify transfer</Button>
    </form>
  );
}

export default function TransactionModal({ transaction: t, onClose, onChange }) {
  const rows = t && [
    ['Reference', t.reference], ['Type', label(t.type)], ['Amount', money(t.amount)], ['From', t.fromAccount || '-'],
    ['To', t.toAccount || '-'], ['Description', t.description || '-'], ['Created', dateTime(t.createdAt)],
    ['Completed', dateTime(t.executedAt)], ...(t.failureReason ? [['Reason', label(t.failureReason)]] : []),
  ];
  return (
    <Modal open={Boolean(t)} title="Transaction details" onClose={onClose}>
      {t && (
        <>
          <div className="mb-3 flex gap-2"><Badge value={t.status} />{t.riskLevel && <Badge value={t.riskLevel} />}</div>
          <dl className="divide-y divide-slate-200 text-sm dark:divide-white/10">
            {rows.map(([k, v]) => <div key={k} className="flex justify-between gap-4 py-2"><dt className="text-slate-500">{k}</dt><dd className="break-all text-right font-medium">{v}</dd></div>)}
          </dl>
          {t.needsVerification && <div className="mt-4"><VerifyForm reference={t.reference} onDone={() => { onClose(); onChange?.(); }} /></div>}
        </>
      )}
    </Modal>
  );
}
