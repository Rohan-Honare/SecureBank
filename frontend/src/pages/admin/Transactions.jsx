import { PageHeader } from '../../components/common/ui';
import TransactionExplorer from '../../components/tables/TransactionExplorer';
import admin from '../../services/adminService';

export default function Transactions() {
  return (
    <>
      <PageHeader title="Transaction monitoring" subtitle="All customers. Read only." />
      <TransactionExplorer fetcher={admin.transactions} />
    </>
  );
}
