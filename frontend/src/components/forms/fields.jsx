import { Eye, EyeOff } from 'lucide-react';
import { useState } from 'react';
import { daysAgo, isoDate } from '../../utils/format';

export const Field = ({ label, error, children }) => (
  <label className="block text-sm font-medium">
    <span className="mb-1 block">{label}</span>
    {children}
    {error && <span className="mt-1 block text-xs text-rose-600">{error}</span>}
  </label>
);

export const Input = ({ label, error, ...props }) => (
  <Field label={label} error={error}><input {...props} className="input" /></Field>
);

export const Select = ({ label, options, ...props }) => (
  <Field label={label}>
    <select {...props} className="input">
      {options.map(([value, text]) => <option key={value} value={value}>{text}</option>)}
    </select>
  </Field>
);

export function PasswordInput({ label = 'Password', ...props }) {
  const [show, setShow] = useState(false);
  return (
    <Field label={label}>
      <span className="relative block">
        <input {...props} type={show ? 'text' : 'password'} className="input pr-10" />
        <button type="button" className="absolute right-3 top-2.5 text-slate-500" onClick={() => setShow(!show)} aria-label={show ? 'Hide password' : 'Show password'}>
          {show ? <EyeOff size={16} /> : <Eye size={16} />}
        </button>
      </span>
    </Field>
  );
}

export function DateRange({ value, onChange }) {
  const set = (patch) => onChange({ ...value, ...patch });
  return (
    <div className="flex flex-wrap items-center gap-2">
      {[7, 30, 90, 365].map((days) => (
        <button key={days} type="button" className={`btn !px-3 ${value.from === daysAgo(days) && value.to === isoDate(new Date()) ? 'btn-primary' : 'btn-secondary'}`}
          onClick={() => onChange({ from: daysAgo(days), to: isoDate(new Date()) })}>{days}d</button>
      ))}
      <input type="date" aria-label="From date" className="input !w-auto" value={value.from} max={value.to} onChange={(e) => set({ from: e.target.value })} />
      <input type="date" aria-label="To date" className="input !w-auto" value={value.to} min={value.from} onChange={(e) => set({ to: e.target.value })} />
    </div>
  );
}
