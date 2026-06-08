import MetricBars from '../../components/MetricBars';
import StatCard from '../../components/StatCard';
import StatusLine from '../../components/StatusLine';
import useApiData from '../../hooks/useApiData';
import { money } from '../../utils/formatters';
import './DashboardPage.css';

export default function DashboardPage() {
  const { data, error, loading } = useApiData('/api/admin/dashboard');
  const stats = [
    ['Total riders', data?.totalRiders ?? 0],
    ['Total drivers', data?.totalDrivers ?? 0],
    ['Completed rides', data?.completedRides ?? 0],
    ['Cancelled rides', data?.cancelledRides ?? 0],
    ['Earnings today', money(data?.totalEarningsToday ?? 0)]
  ];

  return (
    <section className="page-stack dashboard-page">
      <StatusLine loading={loading} error={error} />
      <div className="stats-grid">
        {stats.map(([label, value]) => <StatCard key={label} label={label} value={value} />)}
      </div>
      <div className="chart-row">
        <MetricBars title="Daily earnings" values={[data?.totalEarningsToday ?? 0, data?.completedRides ?? 0]} />
        <MetricBars title="Closed rides" values={[data?.completedRides ?? 0, data?.cancelledRides ?? 0]} />
      </div>
    </section>
  );
}
