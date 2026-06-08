import { useState } from 'react';
import { Power, PowerOff, Trash2 } from 'lucide-react';
import DataTable from '../../components/DataTable';
import SearchBox from '../../components/SearchBox';
import StatusLine from '../../components/StatusLine';
import useApiData from '../../hooks/useApiData';
import { api } from '../../services/api';
import './DriversPage.css';

export default function DriversPage() {
  const [search, setSearch] = useState('');
  const [actionError, setActionError] = useState('');
  const [busyAction, setBusyAction] = useState('');
  const path = `/api/admin/drivers${search ? `?search=${encodeURIComponent(search)}` : ''}`;
  const { data, error, loading, refresh } = useApiData(path, [search]);

  async function action(driverId, name, method = 'POST') {
    setActionError('');
    setBusyAction(`${driverId}-${name}`);
    try {
      const suffix = method === 'DELETE' ? '' : `/${name}`;
      await api(`/api/admin/drivers/${driverId}${suffix}`, { method });
      refresh();
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyAction('');
    }
  }

  return (
    <section className="page-stack drivers-page">
      <SearchBox value={search} onChange={setSearch} placeholder="Search drivers" />
      <StatusLine loading={loading} error={error || actionError} />
      <DataTable
        columns={['Name', 'Vehicle', 'Rating', 'Active', 'Status', 'Trips', 'Actions']}
        rows={(data ?? []).map((driver) => [
          driver.user?.fullName,
          driver.vehicles?.[0]?.vehicleType ?? '-',
          driver.averageRating ? `${driver.averageRating.toFixed(1)} (${driver.ratingCount})` : '-',
          driver.user?.isActive ? 'Yes' : 'No',
          driver.availabilityStatus,
          driver.totalTrips,
          <div className="driver-actions" key={driver.id}>
            <button
              disabled={busyAction === `${driver.id}-enable`}
              title="Enable driver login"
              onClick={() => action(driver.id, 'enable')}
            >
              <Power size={16} />
              Enable
            </button>
            <button
              disabled={busyAction === `${driver.id}-disable`}
              title="Disable driver login"
              onClick={() => action(driver.id, 'disable')}
            >
              <PowerOff size={16} />
              Disable
            </button>
            <button
              disabled={busyAction === `${driver.id}-delete`}
              title="Delete driver account"
              onClick={() => action(driver.id, 'delete', 'DELETE')}
            >
              <Trash2 size={16} />
              Delete
            </button>
          </div>
        ])}
      />
    </section>
  );
}
