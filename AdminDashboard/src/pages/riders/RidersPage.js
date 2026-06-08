import { useState } from 'react';
import { Trash2 } from 'lucide-react';
import DataTable from '../../components/DataTable';
import SearchBox from '../../components/SearchBox';
import StatusLine from '../../components/StatusLine';
import useApiData from '../../hooks/useApiData';
import { api } from '../../services/api';
import './RidersPage.css';

export default function RidersPage() {
  const [search, setSearch] = useState('');
  const [actionError, setActionError] = useState('');
  const [busyId, setBusyId] = useState('');
  const path = `/api/admin/riders${search ? `?search=${encodeURIComponent(search)}` : ''}`;
  const { data, error, loading, refresh } = useApiData(path, [search]);

  async function deleteRider(id) {
    setActionError('');
    setBusyId(id);
    try {
      await api(`/api/admin/riders/${id}`, { method: 'DELETE' });
      refresh();
    } catch (err) {
      setActionError(err.message);
    } finally {
      setBusyId('');
    }
  }

  return (
    <section className="page-stack riders-page">
      <SearchBox value={search} onChange={setSearch} placeholder="Search riders" />
      <StatusLine loading={loading} error={error || actionError} />
      <DataTable
        columns={['Name', 'Email', 'Phone', 'Active', 'Actions']}
        rows={(data ?? []).map((rider) => [
          rider.user?.fullName,
          rider.user?.email ?? '-',
          rider.user?.phoneNumber ?? '-',
          rider.user?.isActive ? 'Yes' : 'No',
          <button key={rider.id} disabled={busyId === rider.id} onClick={() => deleteRider(rider.id)}>
            <Trash2 size={16} />
            Delete
          </button>
        ])}
      />
    </section>
  );
}
