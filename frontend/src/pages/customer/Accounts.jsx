import { Download, Plus } from 'lucide-react';
import { useState } from 'react';
import { Async, Badge, Button, Card, EmptyState, PageHeader } from '../../components/common/ui';
import { DateRange, Select } from '../../components/forms/fields';
import { FormModal } from '../../components/modals/Modal';
import DataTable from '../../components/tables/DataTable';
import useFetch from '../../hooks/useFetch';
import { listAccounts, openAccount, statement, statementCsv } from '../../services/accountService';
import { dateTime, daysAgo, isoDate, label, money } from '../../utils/format';

const columns = [
  { key: 'at', label: 'Date', render: (l) => dateTime(l.at) },
  { key: 'reference', label: 'Reference' },
  { key: 'description', label: 'Description', render: (l) => l.description || '-' },
  { key: 'direction', label: 'Type', render: (l) => label(l.direction) },
  { key: 'amount', label: 'Amount', render: (l) => money(l.amount) },
  { key: 'balanceAfter', label: 'Balance', render: (l) => money(l.balanceAfter) },
];

function Statement({ account }) {
  const [range, setRange] = useState({ from: daysAgo(90), to: isoDate(new Date()) });
  const query = useFetch(() => statement(account.id, range), [account.id, range.from, range.to]);
  const credits = query.data?.filter((l) => l.direction === 'CREDIT').length || 0;
  return (
    <Card className="mt-5">
      <div className="mb-3 flex flex-wrap items-center justify-between gap-2">
        <h2 className="font-semibold">Statement for {account.accountNumber}</h2>
        <Button variant="secondary" onClick={() => statementCsv(account.id, range)}><Download size={16} />CSV</Button>
      </div>
      <DateRange value={range} onChange={setRange} />
      {query.data && <p className="my-3 text-sm text-slate-500">{query.data.length} entries: {credits} in, {query.data.length - credits} out</p>}
      <DataTable columns={columns} rows={query.data} loading={query.loading} error={query.error} onRetry={query.reload} rowKey="reference" empty="No entries in this period" />
    </Card>
  );
}

export default function Accounts() {
  const query = useFetch(listAccounts, [], 10000);
  const [selected, setSelected] = useState(null);
  const [opening, setOpening] = useState(false);
  const [type, setType] = useState('SAVINGS');
  const active = query.data?.find((a) => a.id === selected) || query.data?.[0];

  return (
    <>
      <PageHeader title="Accounts" subtitle="Balances and statements">
        <Button onClick={() => setOpening(true)}><Plus size={16} />Open account</Button>
      </PageHeader>
      <Async query={query}>{(accounts) => (accounts.length === 0 ? <EmptyState text="Open your first account, then visit a teller to deposit money." /> : (
        <>
          <div className="grid gap-4 sm:grid-cols-2 xl:grid-cols-3">
            {accounts.map((a) => (
              <button key={a.id} onClick={() => setSelected(a.id)} aria-pressed={active?.id === a.id}
                className={`rounded-2xl bg-gradient-to-br from-navy-800 to-navy-500 p-5 text-left text-white shadow-lg transition hover:-translate-y-1 ${active?.id === a.id ? 'ring-4 ring-sky-400' : ''}`}>
                <div className="flex justify-between text-sm"><span>{label(a.type)}</span><Badge value={a.status} /></div>
                <p className="mt-4 text-2xl font-bold">{money(a.balance)}</p>
                <p className="mt-2 font-mono text-sm tracking-widest">{a.accountNumber}</p>
              </button>
            ))}
          </div>
          {active && <Statement account={active} />}
        </>
      ))}</Async>
      <FormModal open={opening} title="Open a new account" onClose={() => setOpening(false)} submitText="Open account" success="Account opened"
        onSubmit={async () => { await openAccount(type); query.reload(); }}>
        <Select label="Account type" value={type} onChange={(e) => setType(e.target.value)} options={[['SAVINGS', 'Savings'], ['CURRENT', 'Current']]} />
      </FormModal>
    </>
  );
}
