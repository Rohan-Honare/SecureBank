import { useState } from 'react';
import { BarCard, LineCard, PieCard } from '../../components/charts/Charts';
import { Async, Card, PageHeader } from '../../components/common/ui';
import StatCard from '../../components/dashboard/StatCard';
import { DateRange } from '../../components/forms/fields';
import useFetch from '../../hooks/useFetch';
import admin from '../../services/adminService';
import { analytics } from '../../services/analyticsService';
import { daysAgo, isoDate, label } from '../../utils/format';

const CARDS = [['Customers', 'totalCustomers'], ['Accounts', 'totalAccounts'], ['Active accounts', 'activeAccounts'], ['Blocked accounts', 'blockedAccounts'],
  ['Transaction volume', 'transactionVolume', true], ['Successful', 'successfulTransactions'], ['Failed', 'failedTransactions'], ['Pending', 'pendingTransactions'],
  ['Flagged', 'flaggedTransactions'], ['Deposits', 'totalDeposits', true], ['Withdrawals', 'totalWithdrawals', true]];

export default function Dashboard() {
  const [range, setRange] = useState({ from: daysAgo(30), to: isoDate(new Date()) });
  const deps = [range.from, range.to];
  const overview = useFetch(() => analytics('admin/overview', range), deps, 15000);
  const daily = useFetch(() => analytics('transactions/daily', range), deps, 30000);
  const status = useFetch(() => analytics('transactions/status', range), deps, 30000);
  const cash = useFetch(() => analytics('transactions/cash-flow', range), deps);
  const queue = useFetch(admin.queue, [], 5000);

  return (
    <>
      <PageHeader title="Bank overview" subtitle="Live figures from the database"><DateRange value={range} onChange={setRange} /></PageHeader>
      <Async query={overview}>{(o) => (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {CARDS.map(([title, key, currency]) => <StatCard key={key} title={title} value={o[key]} currency={currency} />)}
        </div>
      )}</Async>
      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <LineCard title="Daily transaction count" query={daily} x="date" series={[['count', 'Transactions']]} />
        <PieCard title="Status distribution" query={status} />
        <BarCard title="Deposits vs withdrawals" query={cash} x="month" series={[['deposits', 'Deposits'], ['withdrawals', 'Withdrawals']]} />
        <Card>
          <h2 className="mb-3 font-semibold">System activity: transaction queue</h2>
          <Async query={queue}>{({ engine, jobs }) => (
            <dl className="grid grid-cols-2 gap-2 text-sm">
              {[['Engine', engine.running ? 'Running' : 'Stopped'], ['Workers', engine.workers], ['Buffered', `${engine.buffered} / ${engine.capacity}`],
                ['Processed', engine.processed], ['Errors', engine.errors], ...Object.entries(jobs).map(([k, v]) => [`${label(k)} jobs`, v])]
                .map(([k, v]) => <div key={k} className="flex justify-between rounded-lg bg-slate-100 px-3 py-2 dark:bg-white/5"><dt>{k}</dt><dd className="font-bold">{v}</dd></div>)}
            </dl>
          )}</Async>
        </Card>
      </div>
    </>
  );
}
