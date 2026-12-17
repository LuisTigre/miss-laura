import { useState } from 'react';
import { searchClients } from '../../api/owner';
import ClientSheet from '../../components/owner/ClientSheet';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { inputClass } from '../../components/ui/classes';
import { useAsync } from '../../hooks/useAsync';

export default function ClientsPage() {
  const [query, setQuery] = useState('');
  const [selected, setSelected] = useState<string | null>(null);
  const clients = useAsync(() => searchClients(query.trim()), `clients:${query.trim()}`);

  return (
    <div className="mx-auto w-full max-w-3xl">
      <div className="border-b border-hud-border px-4 py-3">
        <div className="relative">
          <span className="material-symbols-outlined pointer-events-none absolute left-3 top-1/2 -translate-y-1/2 text-[20px] text-text-dimmed">search</span>
          <input
            className={`${inputClass} pl-10`}
            type="search"
            placeholder="Search by name, phone or email"
            aria-label="Search clients"
            value={query}
            onChange={(e) => setQuery(e.target.value)}
          />
        </div>
      </div>

      {clients.error && <ErrorNotice message={clients.error} onRetry={clients.reload} />}
      {clients.loading && !clients.data && <Spinner />}
      {clients.data && clients.data.length === 0 && (
        <EmptyState icon="group" title={query ? 'No clients found' : 'No clients yet'}>
          {query ? 'Try another name or number.' : 'Clients appear here after their first booking.'}
        </EmptyState>
      )}
      <ul>
        {clients.data?.map((client) => (
          <li key={client.id}>
            <button
              type="button"
              onClick={() => setSelected(client.id)}
              className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3 text-left hover:bg-hover"
            >
              <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand/15 font-display text-[15px] font-bold text-brand">
                {client.fullName.trim().charAt(0).toUpperCase()}
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate text-[15px] font-semibold">{client.fullName}</span>
                <span className="block truncate text-[12px] text-text-dimmed">{[client.phone, client.email].filter(Boolean).join(' · ') || 'No contact details'}</span>
              </span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </button>
          </li>
        ))}
      </ul>

      {selected && <ClientSheet clientId={selected} onClose={() => setSelected(null)} onChanged={clients.reload} />}
    </div>
  );
}
