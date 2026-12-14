import { Input } from './fields';

export default function BeneficiaryFields({ form, setForm }) {
  const field = (name) => ({ required: true, value: form[name], onChange: (e) => setForm({ ...form, [name]: e.target.value }) });
  return (
    <>
      <Input label="Account number (12 digits)" pattern="\d{12}" inputMode="numeric" {...field('accountNumber')} />
      <Input label="Account holder name" {...field('holderName')} />
      <Input label="Nickname" maxLength={60} {...field('nickname')} />
    </>
  );
}
