import { PageHeader } from '../../components/common/ui';
import TransactionExplorer from '../../components/tables/TransactionExplorer';
import { exportTransactions, listTransactions } from '../../services/transactionService';

export default function Transactions() {
  return (
    <>
      <PageHeader title="Transaction history" subtitle="Select a row for details" />
      <TransactionExplorer fetcher={listTransactions} onExport={exportTransactions} />
    </>
  );
}
