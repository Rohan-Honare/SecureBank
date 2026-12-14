import { AnimatePresence, motion } from 'framer-motion';
import { CheckCircle2, Clock, Loader2, ShieldAlert, XCircle } from 'lucide-react';
import { useEffect, useMemo, useState } from 'react';
import { Link, useLocation } from 'react-router-dom';
import { Async, Button, Card, EmptyState, ErrorState, PageHeader } from '../../components/common/ui';
import BeneficiaryFields from '../../components/forms/BeneficiaryFields';
import { Input, PasswordInput, Select } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import { VerifyForm } from '../../components/modals/TransactionModal';
import useFetch from '../../hooks/useFetch';
import { errorMessage } from '../../services/api';
import { listAccounts } from '../../services/accountService';
import { addBeneficiary, listBeneficiaries, verifyBeneficiary } from '../../services/beneficiaryService';
import { submitTransfer, transferStatus } from '../../services/transactionService';
import { label, money, newKey } from '../../utils/format';
import { validAmount } from '../../utils/validators';

const STEPS = ['Account', 'Beneficiary', 'Amount', 'Review', 'Confirm'];
const blank = { accountNumber: '', holderName: '', nickname: '' };

function Result({ initial, onAgain }) {
  const [t, setT] = useState(initial);
  const waiting = t.status === 'PENDING' || t.status === 'PROCESSING';
  useEffect(() => {
    if (!waiting) return undefined;
    const timer = setInterval(() => transferStatus(t.reference).then(setT).catch(() => {}), 1500);
    return () => clearInterval(timer);
  }, [waiting, t.reference]);

  const [Icon, color, title] = {
    SUCCESS: [CheckCircle2, 'text-emerald-500', 'Money sent'],
    FAILED: [XCircle, 'text-rose-500', 'Transfer failed'],
    FLAGGED: [ShieldAlert, 'text-amber-500', 'Held for a security check'],
  }[t.status] || [Loader2, 'text-sky-500 animate-spin', 'Processing your transfer'];
  const verification = { SUCCESS: 'Passed', FLAGGED: 'Review required', FAILED: t.failureReason ? label(t.failureReason) : 'Failed' }[t.status] || 'Checking';

  return (
    <Card className="mx-auto max-w-md text-center" aria-live="polite">
      <motion.div key={t.status} initial={{ scale: 0.4 }} animate={{ scale: 1 }}><Icon size={64} className={`mx-auto ${color}`} /></motion.div>
      <h2 className="mt-3 text-xl font-bold">{title}</h2>
      <p className="text-2xl font-bold">{money(t.amount)}</p>
      <p className="mt-2 font-mono text-xs">{t.reference}</p>
      <p className="mt-2 text-sm text-slate-500">Fraud verification: {verification}</p>
      {t.status === 'FLAGGED' && <p className="mt-1 text-sm">No money has left your account.</p>}
      {waiting && <p className="mt-1 flex items-center justify-center gap-1 text-sm text-slate-500"><Clock size={14} />You can leave this page. Processing continues.</p>}
      {t.needsVerification && <div className="mt-4 text-left"><VerifyForm reference={t.reference} onDone={setT} /></div>}
      <div className="mt-5 flex justify-center gap-2">
        <Button onClick={onAgain}>New transfer</Button>
        <Link className="btn btn-secondary" to="/customer/transactions">History</Link>
      </div>
    </Card>
  );
}

export default function Transfer() {
  const preset = useLocation().state || {};
  const accounts = useFetch(listAccounts);
  const people = useFetch(listBeneficiaries);
  const initial = { source: '', beneficiary: preset.beneficiaryId || '', amount: preset.amount || '', description: '' };
  const [form, setForm] = useState(initial);
  const [step, setStep] = useState(0);
  const [confirmed, setConfirmed] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState(null);
  const [result, setResult] = useState(null);
  const [adding, setAdding] = useState(false);
  const [add, setAdd] = useState(blank);
  const [password, setPassword] = useState('');
  // Same details keep the same key, so a retry after a lost response cannot pay twice.
  const key = useMemo(newKey, [form.source, form.beneficiary, form.amount, form.description]);

  const set = (name) => (e) => { setForm({ ...form, [name]: e.target.value }); setConfirmed(false); setError(null); };
  const source = accounts.data?.find((a) => String(a.id) === String(form.source));
  const beneficiary = people.data?.find((b) => String(b.id) === String(form.beneficiary));
  const ready = [Boolean(source), Boolean(beneficiary), validAmount(String(form.amount)), true, confirmed];

  const submit = async () => {
    setBusy(true);
    setError(null);
    try {
      setResult(await submitTransfer({ sourceAccountId: source.id, beneficiaryId: beneficiary.id, amount: String(form.amount), description: form.description }, key));
    } catch (e) {
      setError(errorMessage(e));
    } finally {
      setBusy(false);
    }
  };
  const reset = () => { setForm({ ...initial, beneficiary: '', amount: '' }); setStep(0); setConfirmed(false); setResult(null); accounts.reload(); };

  if (result) return <Result initial={result} onAgain={reset} />;
  return (
    <>
      <PageHeader title="Transfer money" subtitle={`Step ${step + 1} of ${STEPS.length}: ${STEPS[step]}`} />
      <div className="mx-auto max-w-xl">
        <div className="mb-4 flex gap-1" aria-hidden="true">{STEPS.map((s, i) => <span key={s} className={`h-2 flex-1 rounded-full transition-colors ${i <= step ? 'bg-navy-500' : 'bg-slate-200 dark:bg-white/10'}`} />)}</div>
        <Card>
          <AnimatePresence mode="wait">
            <motion.form key={step} initial={{ opacity: 0, x: 20 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -20 }} transition={{ duration: 0.15 }}
              className="space-y-4" onSubmit={(e) => { e.preventDefault(); if (ready[step]) (step === 4 ? submit() : setStep(step + 1)); }}>
              {step === 0 && (
                <Async query={accounts}>{(list) => (list.some((a) => a.status === 'ACTIVE') ? (
                  <Select label="From account" value={form.source} onChange={set('source')}
                    options={[['', 'Choose…'], ...list.filter((a) => a.status === 'ACTIVE').map((a) => [a.id, `${a.accountNumber}: ${money(a.balance)}`])]} />
                ) : <EmptyState text="You need an active account first." />)}</Async>
              )}
              {step === 1 && (
                <>
                  <Select label="To beneficiary" value={form.beneficiary} onChange={set('beneficiary')}
                    options={[['', 'Choose…'], ...(people.data || []).filter((b) => b.status === 'VERIFIED').map((b) => [b.id, `${b.nickname}: ${b.holderName} (${b.accountNumber})`])]} />
                  <Button variant="secondary" onClick={() => { setAdd(blank); setPassword(''); setAdding(true); }}>Add new beneficiary</Button>
                </>
              )}
              {step === 2 && (
                <>
                  <Input label="Amount (INR)" type="number" min="1" step="0.01" autoFocus value={form.amount} onChange={set('amount')}
                    error={form.amount && !validAmount(String(form.amount)) ? 'Enter at least 1, with up to 2 decimals' : null} />
                  <Input label="Description (optional)" maxLength={255} value={form.description} onChange={set('description')} />
                </>
              )}
              {step >= 3 && source && beneficiary && (
                <dl className="space-y-2 text-sm">
                  {[['From', source.accountNumber], ['To', `${beneficiary.holderName} (${beneficiary.accountNumber})`], ['Amount', money(form.amount)], ['Description', form.description || '-']]
                    .map(([k, v]) => <div key={k} className="flex justify-between gap-4"><dt className="text-slate-500">{k}</dt><dd className="text-right font-semibold">{v}</dd></div>)}
                </dl>
              )}
              {step === 4 && (
                <label className="flex items-start gap-2 text-sm">
                  <input type="checkbox" className="mt-1" checked={confirmed} onChange={(e) => setConfirmed(e.target.checked)} />
                  I have checked the recipient and amount. Send this money.
                </label>
              )}
              {error && <ErrorState message={error} />}
              <div className="flex justify-between">
                <Button variant="secondary" disabled={step === 0 || busy} onClick={() => setStep(step - 1)}>Back</Button>
                <Button type="submit" loading={busy} disabled={!ready[step]}>{step === 4 ? 'Send money' : 'Continue'}</Button>
              </div>
            </motion.form>
          </AnimatePresence>
        </Card>
      </div>
      <FormModal open={adding} title="Add and verify beneficiary" onClose={() => setAdding(false)} submitText="Add and verify" success="Beneficiary ready"
        onSubmit={async () => {
          const existing = people.data?.find((b) => b.nickname === add.nickname && b.status !== 'VERIFIED');
          const b = existing || await addBeneficiary(add);
          await verifyBeneficiary(b.id, password).finally(() => people.reload());
          setForm((f) => ({ ...f, beneficiary: b.id }));
        }}>
        <BeneficiaryFields form={add} setForm={setAdd} />
        <PasswordInput label="Your password" required value={password} onChange={(e) => setPassword(e.target.value)} />
      </FormModal>
    </>
  );
}
