import { useState } from 'react';
import { Trash2 } from 'lucide-react';
import DataTable from '../../components/DataTable';
import StatusLine from '../../components/StatusLine';
import useApiData from '../../hooks/useApiData';
import { api } from '../../services/api';
import { money } from '../../utils/formatters';
import './RidesPage.css';

const rideStatuses = ['', 'Completed', 'Cancelled'];
const closedRideStatuses = new Set(['Completed', 'Cancelled']);

export default function RidesPage() {
  const [status, setStatus] = useState('');
  const [actionError, setActionError] = useState('');
  const [busyId, setBusyId] = useState('');
  const path = `/api/admin/rides${status ? `?status=${status}` : ''}`;
  const { data, error, loading, refresh } = useApiData(path, [status]);
  const visibleRides = (data ?? []).filter((ride) => closedRideStatuses.has(ride.status));

  async function deleteRide(ride) {
    const riderName = ride.rider?.user?.fullName ?? 'this rider';
    const ok = window.confirm(`Delete the ride for ${riderName}? This cannot be undone.`);
    if (!ok) return;

    setActionError('');
    setBusyId(ride.id);
    try {
      await api(`/api/admin/rides/${ride.id}`, { method: 'DELETE' });
      refresh();
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyId('');
    }
  }

  return (
    <section className="page-stack rides-page">
      <div className="segmented">
        {rideStatuses.map((item) => (
          <button className={status === item ? 'active' : ''} key={item || 'All'} onClick={() => setStatus(item)}>
            {item || 'All'}
          </button>
        ))}
      </div>
      <StatusLine loading={loading} error={error || actionError} />
      <DataTable
        columns={['Rider', 'Driver', 'Pickup', 'Destination', 'Fare', 'Status', 'Payment', 'Actions']}
        rows={visibleRides.map((ride) => [
          ride.rider?.user?.fullName ?? '-',
          ride.driver?.user?.fullName ?? 'Matching',
          ride.pickupAddress ?? '-',
          ride.destinationAddress ?? '-',
          money(ride.fareAmount),
          ride.status,
          ride.payment?.status ?? '-',
          <button
            className="ride-delete"
            disabled={busyId === ride.id}
            key={ride.id}
            onClick={() => deleteRide(ride)}
            title="Delete ride"
          >
            <Trash2 size={16} />
            Delete
          </button>
        ])}
      />
    </section>
  );
}
