import { useState } from 'react';
import { Link } from 'react-router-dom';
import { BarCard, LineCard, PieCard } from '../../components/charts/Charts';
import { Card, PageHeader } from '../../components/common/ui';
import StatCard from '../../components/dashboard/StatCard';
import { DateRange } from '../../components/forms/fields';
import AlertTable from '../../components/tables/AlertTable';
import useFetch from '../../hooks/useFetch';
import { analytics } from '../../services/analyticsService';
import { listAlerts } from '../../services/fraudService';
import { daysAgo, isoDate } from '../../utils/format';

export default function Dashboard() {
  const [range, setRange] = useState({ from: daysAgo(90), to: isoDate(new Date()) });
  const deps = [range.from, range.to];
  const overview = useFetch(() => analytics('fraud/overview', range), deps, 10000);
  const trends = useFetch(() => analytics('fraud/trends', range), deps, 30000);
  const risk = useFetch(() => analytics('fraud/risk-distribution', range), deps, 30000);
  const recent = useFetch(() => listAlerts({ size: 5 }), [], 10000);
  const o = overview.data || {};

  return (
    <>
      <PageHeader title="Fraud monitoring" subtitle="Updates every 10 seconds"><DateRange value={range} onChange={setRange} /></PageHeader>
      <div className="grid gap-4 sm:grid-cols-3 xl:grid-cols-5">
        {[['Fraud alerts', 'totalAlerts'], ['High risk', 'highRisk'], ['Medium risk', 'mediumRisk'], ['Low risk', 'lowRisk'], ['Pending investigations', 'pendingInvestigations']]
          .map(([title, key]) => <StatCard key={key} title={title} value={o[key]} />)}
      </div>
      <div className="mt-4 grid gap-4 lg:grid-cols-2">
        <LineCard title="Monthly fraud trend" query={trends} rows={trends.data?.monthly} x="month" series={[['alerts', 'Alerts'], ['approved', 'Approved'], ['rejected', 'Rejected']]} />
        <PieCard title="Risk level distribution" query={risk} />
        <BarCard title="Detections by rule" query={trends} rows={trends.data?.rules} x="name" series={[['value', 'Times triggered']]} />
      </div>
      <Card className="mt-4">
        <div className="mb-3 flex justify-between"><h2 className="font-semibold">Recent flagged transactions</h2><Link className="text-sm font-semibold text-navy-500 dark:text-sky-300" to="/analyst/alerts">All alerts →</Link></div>
        <AlertTable query={recent} />
      </Card>
    </>
  );
}
