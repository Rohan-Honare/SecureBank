import { Pencil, Plus, ShieldCheck, Trash2 } from 'lucide-react';
import { useState } from 'react';
import { Async, Badge, Button, Card, EmptyState, PageHeader } from '../../components/common/ui';
import BeneficiaryFields from '../../components/forms/BeneficiaryFields';
import { Input, PasswordInput } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import useFetch from '../../hooks/useFetch';
import { addBeneficiary, deleteBeneficiary, listBeneficiaries, renameBeneficiary, verifyBeneficiary } from '../../services/beneficiaryService';

const blank = { accountNumber: '', holderName: '', nickname: '' };

export default function Beneficiaries() {
  const query = useFetch(listBeneficiaries);
  const [search, setSearch] = useState('');
  const [modal, setModal] = useState({ type: null });
  const [form, setForm] = useState(blank);
  const [value, setValue] = useState('');
  const open = (type, target) => { setModal({ type, target }); setValue(type === 'rename' ? target.nickname : ''); setForm(blank); };
  const common = (type) => ({ open: modal.type === type, onClose: () => setModal({ type: null }) });
  const run = async (action) => { await action(); query.reload(); };

  return (
    <>
      <PageHeader title="Beneficiaries" subtitle="People you can send money to">
        <Button onClick={() => open('add')}><Plus size={16} />Add beneficiary</Button>
      </PageHeader>
      <input className="input mb-4 max-w-sm" placeholder="Search by name…" aria-label="Search beneficiaries" value={search} onChange={(e) => setSearch(e.target.value)} />
      <Async query={query}>{(list) => {
        const shown = list.filter((b) => `${b.nickname} ${b.holderName}`.toLowerCase().includes(search.toLowerCase()));
        if (!shown.length) return <EmptyState text="No beneficiaries found" />;
        return (
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {shown.map((b) => (
              <Card key={b.id} whileHover={{ y: -3 }}>
                <div className="flex justify-between gap-2"><h2 className="font-bold">{b.nickname}</h2><Badge value={b.status} /></div>
                <p className="text-sm text-slate-500">{b.holderName}</p>
                <p className="font-mono text-sm">{b.accountNumber}</p>
                {b.recentlyAdded && <p className="mt-2 text-xs font-semibold text-amber-600">Recently added: large transfers are checked</p>}
                <div className="mt-4 flex gap-2">
                  {b.status !== 'VERIFIED' && <Button onClick={() => open('verify', b)}><ShieldCheck size={15} />Verify</Button>}
                  <Button variant="secondary" onClick={() => open('rename', b)} aria-label={`Edit ${b.nickname}`}><Pencil size={15} /></Button>
                  <Button variant="secondary" onClick={() => open('delete', b)} aria-label={`Delete ${b.nickname}`}><Trash2 size={15} /></Button>
                </div>
              </Card>
            ))}
          </div>
        );
      }}</Async>
      <FormModal {...common('add')} title="Add beneficiary" submitText="Add" success="Added. Verify it before sending money." onSubmit={() => run(() => addBeneficiary(form))}>
        <BeneficiaryFields form={form} setForm={setForm} />
      </FormModal>
      <FormModal {...common('verify')} title={`Verify ${modal.target?.nickname}`} submitText="Verify" success="Beneficiary verified" onSubmit={() => run(() => verifyBeneficiary(modal.target.id, value))}>
        <PasswordInput label="Your password" required value={value} onChange={(e) => setValue(e.target.value)} />
      </FormModal>
      <FormModal {...common('rename')} title="Edit nickname" success="Saved" onSubmit={() => run(() => renameBeneficiary(modal.target.id, value))}>
        <Input label="Nickname" required maxLength={60} value={value} onChange={(e) => setValue(e.target.value)} />
      </FormModal>
      <FormModal {...common('delete')} title="Delete beneficiary" danger submitText="Delete" success="Deleted" onSubmit={() => run(() => deleteBeneficiary(modal.target.id))}>
        <p className="text-sm">Remove {modal.target?.nickname}? Past transactions stay in your history.</p>
      </FormModal>
    </>
  );
}
