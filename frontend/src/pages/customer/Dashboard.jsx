import { ArrowDownLeft, ArrowUpRight, Eye, EyeOff, Hash, Send, Star, Wallet } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { BarCard, LineCard } from '../../components/charts/Charts';
import { Async, Card, EmptyState, PageHeader } from '../../components/common/ui';
import QuickTransfer from '../../components/dashboard/QuickTransfer';
import RecentTransactions from '../../components/dashboard/RecentTransactions';
import StatCard from '../../components/dashboard/StatCard';
import { DateRange } from '../../components/forms/fields';
import TransactionModal from '../../components/modals/TransactionModal';
import { useAuth } from '../../context/AuthContext';
import { useNotifications } from '../../context/NotificationContext';
import useFetch from '../../hooks/useFetch';
import { analytics } from '../../services/analyticsService';
import { listBeneficiaries } from '../../services/beneficiaryService';
import { listTransactions } from '../../services/transactionService';
import { dateTime, daysAgo, isoDate } from '../../utils/format';

const readFavorites = () => { try { return JSON.parse(localStorage.getItem('favorites')) || []; } catch { return []; } };

export default function Dashboard() {
  const { user } = useAuth();
  const { items: notifications } = useNotifications();
  const [range, setRange] = useState({ from: daysAgo(30), to: isoDate(new Date()) });
  const [hidden, setHidden] = useState(false);
  const [selected, setSelected] = useState(null);
  const [search, setSearch] = useState('');
  const [favorites, setFavorites] = useState(readFavorites);
  const overview = useFetch(() => analytics('customer/overview', range), [range.from, range.to], 15000);
  const series = useFetch(() => analytics('customer/transactions', range), [range.from, range.to]);
  const recent = useFetch(() => listTransactions({ size: 6, q: search || undefined }), [search], 10000);
  const people = useFetch(listBeneficiaries);
  const verified = (people.data || []).filter((b) => b.status === 'VERIFIED')
    .sort((a, b) => favorites.includes(b.id) - favorites.includes(a.id));

  const toggleFavorite = (id) => {
    const next = favorites.includes(id) ? favorites.filter((f) => f !== id) : [...favorites, id];
    setFavorites(next);
    try { localStorage.setItem('favorites', JSON.stringify(next)); } catch { /* storage blocked */ }
  };
  const o = overview.data || {};
  const eye = <button onClick={() => setHidden(!hidden)} aria-label={hidden ? 'Show balance' : 'Hide balance'}>{hidden ? <EyeOff size={18} /> : <Eye size={18} />}</button>;

  return (
    <>
      <PageHeader title={`Hello, ${user.fullName.split(' ')[0]}`} subtitle="Your money at a glance">
        <Link className="btn btn-primary" to="/customer/transfer"><Send size={16} />Send money</Link>
        <Link className="btn btn-secondary" to="/customer/accounts">Accounts</Link>
      </PageHeader>
      <div className="mb-4"><DateRange value={range} onChange={setRange} /></div>
      <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <StatCard title="Total balance" value={o.totalBalance} currency icon={Wallet} hidden={hidden} action={eye} />
        <StatCard title="Money sent" value={o.totalSent} currency icon={ArrowUpRight} hidden={hidden} />
        <StatCard title="Money received" value={o.totalReceived} currency icon={ArrowDownLeft} hidden={hidden} />
        <StatCard title="Transactions this month" value={o.monthlyCount} icon={Hash} />
      </div>
      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <BarCard title="Spending overview" query={series} x="date" series={[['sent', 'Sent'], ['received', 'Received']]} />
        <LineCard title="Transaction activity" query={series} x="date" series={[['count', 'Transactions']]} />
      </div>
      <div className="mt-4 grid gap-4 lg:grid-cols-3">
        <Card className="lg:col-span-2">
          <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
            <h2 className="font-semibold">Recent transactions</h2>
            <input className="input !w-52" placeholder="Search…" aria-label="Search recent transactions" value={search} onChange={(e) => setSearch(e.target.value)} />
          </div>
          <RecentTransactions query={recent} onSelect={setSelected} />
          <Link to="/customer/transactions" className="mt-3 block text-sm font-semibold text-navy-500 dark:text-sky-300">All transactions →</Link>
        </Card>
        <div className="space-y-4">
          <Card><h2 className="mb-3 font-semibold">Quick transfer</h2><QuickTransfer beneficiaries={verified} /></Card>
          <Card>
            <h2 className="mb-2 font-semibold">Favourite beneficiaries</h2>
            <Async query={people}>{() => (verified.length === 0 ? <EmptyState text="No verified beneficiaries" /> : (
              <ul className="space-y-2 text-sm">{verified.slice(0, 5).map((b) => (
                <li key={b.id} className="flex items-center justify-between">
                  <span>{b.nickname} <span className="text-slate-500">{b.accountNumber}</span></span>
                  <button onClick={() => toggleFavorite(b.id)} aria-label={`Toggle favourite ${b.nickname}`}>
                    <Star size={16} className={favorites.includes(b.id) ? 'fill-amber-400 text-amber-400' : 'text-slate-400'} />
                  </button>
                </li>))}
              </ul>))}
            </Async>
          </Card>
          <Card>
            <h2 className="mb-2 font-semibold">Recent notifications</h2>
            <ul className="space-y-2 text-sm">{notifications.slice(0, 4).map((n) => <li key={n.id}><strong>{n.title}</strong><span className="block text-xs text-slate-500">{dateTime(n.at)}</span></li>)}</ul>
            {notifications.length === 0 && <EmptyState />}
          </Card>
        </div>
      </div>
      <TransactionModal transaction={selected} onClose={() => setSelected(null)} onChange={recent.reload} />
    </>
  );
}
