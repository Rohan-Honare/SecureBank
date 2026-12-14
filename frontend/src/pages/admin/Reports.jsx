import { useState } from 'react';
import { BarCard, LineCard, PieCard } from '../../components/charts/Charts';
import { PageHeader } from '../../components/common/ui';
import { DateRange } from '../../components/forms/fields';
import useFetch from '../../hooks/useFetch';
import { analytics } from '../../services/analyticsService';
import { daysAgo, isoDate } from '../../utils/format';

export default function Reports() {
  const [range, setRange] = useState({ from: daysAgo(365), to: isoDate(new Date()) });
  const useReport = (path) => useFetch(() => analytics(path, range), [range.from, range.to]);
  const daily = useReport('transactions/daily');
  const monthly = useReport('transactions/monthly');
  const status = useReport('transactions/status');
  const cash = useReport('transactions/cash-flow');
  const customers = useReport('transactions/customers');

  return (
    <>
      <PageHeader title="Reports" subtitle="Aggregated by the server for the selected dates"><DateRange value={range} onChange={setRange} /></PageHeader>
      <div className="grid gap-4 lg:grid-cols-2">
        <LineCard title="Daily transaction volume (INR)" query={daily} x="date" series={[['amount', 'Successful amount']]} />
        <BarCard title="Monthly transaction volume (INR)" query={monthly} x="month" series={[['amount', 'Successful amount']]} />
        <PieCard title="Transaction status" query={status} />
        <BarCard title="Deposits vs withdrawals" query={cash} x="month" series={[['deposits', 'Deposits'], ['withdrawals', 'Withdrawals']]} />
        <BarCard title="Customer transfer activity" query={customers} x="name" series={[['count', 'Transfers']]} />
      </div>
    </>
  );
}
