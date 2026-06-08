import DataTable from '../../components/DataTable';
import StatCard from '../../components/StatCard';
import StatusLine from '../../components/StatusLine';
import useApiData from '../../hooks/useApiData';
import { money } from '../../utils/formatters';
import './EarningsPage.css';

export default function EarningsPage() {
  const { data, error, loading } = useApiData('/api/admin/earnings');

  return (
    <section className="page-stack earnings-page">
      <StatusLine loading={loading} error={error} />
      <div className="earnings-stats">
        <StatCard label="Today" value={money(data?.totalToday ?? 0)} />
        <StatCard label="This week" value={money(data?.weekly ?? 0)} />
        <StatCard label="This month" value={money(data?.monthly ?? 0)} />
      </div>
      <DataTable
        columns={['Driver ID', 'Rides', 'Earnings']}
        rows={(data?.perDriver ?? []).map((item) => [item.driverId ?? 'Unassigned', item.rides, money(item.earnings)])}
      />
    </section>
  );
}
