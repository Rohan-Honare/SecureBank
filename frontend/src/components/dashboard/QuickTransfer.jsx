import { useState } from 'react';
import { useNavigate } from 'react-router-dom';
import { Button } from '../common/ui';
import { Input, Select } from '../forms/fields';

/** Collects the basics, then hands over to the full review-and-confirm flow. */
export default function QuickTransfer({ beneficiaries }) {
  const [form, setForm] = useState({ beneficiaryId: '', amount: '' });
  const navigate = useNavigate();
  return (
    <form className="space-y-3" onSubmit={(e) => { e.preventDefault(); navigate('/customer/transfer', { state: form }); }}>
      <Select label="Beneficiary" required value={form.beneficiaryId} onChange={(e) => setForm({ ...form, beneficiaryId: e.target.value })}
        options={[['', 'Choose…'], ...beneficiaries.map((b) => [b.id, `${b.nickname} (${b.accountNumber})`])]} />
      <Input label="Amount (INR)" type="number" min="1" step="0.01" required value={form.amount} onChange={(e) => setForm({ ...form, amount: e.target.value })} />
      <Button type="submit" className="w-full">Continue</Button>
    </form>
  );
}
