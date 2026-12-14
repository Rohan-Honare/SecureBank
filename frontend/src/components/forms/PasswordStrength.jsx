import { passwordChecks } from '../../utils/validators';

export default function PasswordStrength({ password }) {
  const checks = passwordChecks(password);
  const score = checks.filter(([, ok]) => ok).length;
  return (
    <div aria-live="polite">
      <div className="flex gap-1">{[0, 1, 2, 3].map((i) => <span key={i} className={`h-1.5 flex-1 rounded ${i < score ? ['bg-rose-500', 'bg-amber-500', 'bg-sky-500', 'bg-emerald-500'][score - 1] : 'bg-slate-200 dark:bg-white/10'}`} />)}</div>
      <ul className="mt-1 grid grid-cols-2 text-xs">{checks.map(([text, ok]) => <li key={text} className={ok ? 'text-emerald-600' : 'text-slate-500'}>{ok ? '✓' : '○'} {text}</li>)}</ul>
    </div>
  );
}
