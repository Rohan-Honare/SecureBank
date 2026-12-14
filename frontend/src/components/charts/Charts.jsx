import { Bar, BarChart, CartesianGrid, Cell, Legend, Line, LineChart, Pie, PieChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts';
import { useTheme } from '../../context/ThemeContext';
import { label, number } from '../../utils/format';
import { Card, EmptyState, ErrorState, Skeleton } from '../common/ui';

export const COLORS = ['#3b82f6', '#10b981', '#f59e0b', '#ef4444', '#8b5cf6', '#06b6d4'];
const BY_NAME = { SUCCESS: '#10b981', FAILED: '#ef4444', FLAGGED: '#f59e0b', PENDING: '#3b82f6', PROCESSING: '#06b6d4', LOW: '#10b981', MEDIUM: '#f59e0b', HIGH: '#ef4444' };

export function ChartCard({ title, query, rows, children }) {
  return (
    <Card>
      <h2 className="mb-3 font-semibold">{title}</h2>
      {query.error ? <ErrorState message={query.error} onRetry={query.reload} />
        : query.loading && !query.data ? <Skeleton rows={4} />
        : !rows?.length ? <EmptyState text="No data for this period" />
        : <div className="h-64" role="img" aria-label={title}><ResponsiveContainer>{children}</ResponsiveContainer></div>}
    </Card>
  );
}

const useAxis = () => {
  const { theme } = useTheme();
  const stroke = theme === 'dark' ? '#94a3b8' : '#64748b';
  return {
    axis: { stroke, fontSize: 11 },
    grid: theme === 'dark' ? '#ffffff1a' : '#e2e8f0',
    tip: { contentStyle: { background: theme === 'dark' ? '#0b1d3c' : '#fff', border: '1px solid #64748b55', borderRadius: 10 }, formatter: (v) => number(v) },
  };
};

// The API sends money as strings; convert only for drawing.
const numeric = (rows, series) => (rows || []).map((r) => ({ ...r, ...Object.fromEntries(series.map(([k]) => [k, Number(r[k] ?? 0)])) }));

function Cartesian({ kind, title, query, rows = query.data, x, series }) {
  const { axis, grid, tip } = useAxis();
  const Chart = kind === 'line' ? LineChart : BarChart;
  return (
    <ChartCard title={title} query={query} rows={rows}>
      <Chart data={numeric(rows, series)} margin={{ left: 8, right: 8 }}>
        <CartesianGrid stroke={grid} vertical={false} />
        <XAxis dataKey={x} {...axis} />
        <YAxis {...axis} tickFormatter={(v) => Intl.NumberFormat('en-IN', { notation: 'compact' }).format(v)} />
        <Tooltip {...tip} />
        <Legend />
        {series.map(([key, name], i) => (kind === 'line'
          ? <Line key={key} dataKey={key} name={name} stroke={COLORS[i]} strokeWidth={2} />
          : <Bar key={key} dataKey={key} name={name} fill={COLORS[i]} radius={[6, 6, 0, 0]} />))}
      </Chart>
    </ChartCard>
  );
}
export const LineCard = (props) => <Cartesian kind="line" {...props} />;
export const BarCard = (props) => <Cartesian kind="bar" {...props} />;

export function PieCard({ title, query, rows = query.data }) {
  const { tip } = useAxis();
  const data = numeric(rows, [['value']]).map((r) => ({ ...r, label: label(r.name) }));
  return (
    <ChartCard title={title} query={query} rows={data}>
      <PieChart>
        <Pie data={data} dataKey="value" nameKey="label" innerRadius={55} outerRadius={85} paddingAngle={2}>
          {data.map((r, i) => <Cell key={r.name} fill={BY_NAME[r.name] || COLORS[i % COLORS.length]} />)}
        </Pie>
        <Tooltip {...tip} />
        <Legend />
      </PieChart>
    </ChartCard>
  );
}
