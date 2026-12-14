import { motion } from 'framer-motion';
import { Inbox, Loader2 } from 'lucide-react';
import { label } from '../../utils/format';

export function Button({ variant = 'primary', loading, children, className = '', type = 'button', ...props }) {
  return (
    <button type={type} {...props} disabled={props.disabled || loading} className={`btn btn-${variant} ${className}`}>
      {loading && <Loader2 size={16} className="animate-spin" />}
      {children}
    </button>
  );
}

export const Card = ({ children, className = '', ...props }) => (
  <motion.section initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} {...props} className={`card ${className}`}>
    {children}
  </motion.section>
);

const tones = {
  green: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-500/20 dark:text-emerald-300',
  red: 'bg-rose-100 text-rose-800 dark:bg-rose-500/20 dark:text-rose-300',
  amber: 'bg-amber-100 text-amber-800 dark:bg-amber-500/20 dark:text-amber-300',
  blue: 'bg-sky-100 text-sky-800 dark:bg-sky-500/20 dark:text-sky-300',
  gray: 'bg-slate-100 text-slate-700 dark:bg-white/10 dark:text-slate-300',
};
const toneOf = {
  SUCCESS: 'green', ACTIVE: 'green', APPROVED: 'green', VERIFIED: 'green', LOW: 'green',
  FAILED: 'red', BLOCKED: 'red', REJECTED: 'red', HIGH: 'red', DEAD: 'red',
  FLAGGED: 'amber', PENDING_VERIFICATION: 'amber', MEDIUM: 'amber', ESCALATED: 'amber',
  PENDING: 'blue', PROCESSING: 'blue', NEW: 'blue', UNDER_REVIEW: 'blue',
};
export const Badge = ({ value }) => (
  <span className={`whitespace-nowrap rounded-full px-2.5 py-1 text-xs font-semibold ${tones[toneOf[value] || 'gray']}`}>{label(value)}</span>
);

export const PageHeader = ({ title, subtitle, children }) => (
  <header className="mb-6 flex flex-wrap items-end justify-between gap-3">
    <div>
      <h1 className="text-2xl font-bold tracking-tight">{title}</h1>
      {subtitle && <p className="text-sm text-slate-500 dark:text-slate-400">{subtitle}</p>}
    </div>
    <div className="flex flex-wrap items-center gap-2">{children}</div>
  </header>
);

export const Skeleton = ({ rows = 3 }) => (
  <div className="space-y-3" role="status" aria-label="Loading">
    {Array.from({ length: rows }, (_, i) => <div key={i} className="h-9 animate-pulse rounded-lg bg-slate-200 dark:bg-white/10" />)}
  </div>
);

export const EmptyState = ({ text = 'Nothing to show yet' }) => (
  <div className="py-10 text-center text-slate-500"><Inbox className="mx-auto mb-2" /><p className="text-sm">{text}</p></div>
);

export const ErrorState = ({ message, onRetry }) => (
  <div role="alert" className="rounded-xl border border-rose-300 bg-rose-50 p-4 text-sm text-rose-800 dark:border-rose-500/30 dark:bg-rose-500/10 dark:text-rose-200">
    {message} {onRetry && <button className="ml-2 font-semibold underline" onClick={() => onRetry()}>Retry</button>}
  </div>
);

export const Tabs = ({ options, value, onChange }) => (
  <div role="tablist" className="inline-flex flex-wrap gap-1 rounded-xl bg-slate-200/70 p-1 dark:bg-white/10">
    {options.map(([key, text]) => (
      <button key={key} role="tab" aria-selected={value === key} onClick={() => onChange(key)}
        className={`rounded-lg px-3 py-1.5 text-sm font-semibold ${value === key ? 'bg-white shadow dark:bg-navy-700' : 'text-slate-600 dark:text-slate-300'}`}>
        {text}
      </button>
    ))}
  </div>
);

/** Renders loading, error or content for a useFetch result. */
export const Async = ({ query, children, rows }) => {
  if (query.loading && !query.data) return <Skeleton rows={rows} />;
  if (query.error && !query.data) return <ErrorState message={query.error} onRetry={query.reload} />;
  return query.data ? children(query.data) : null;
};
