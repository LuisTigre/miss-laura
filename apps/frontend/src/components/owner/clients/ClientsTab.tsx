import { useEffect, useMemo, useState } from 'react';
import { exportClients, listClientRows, listGroups, listServices } from '../../../api/owner';
import { useAsync } from '../../../hooks/useAsync';
import { useLoyaltyEnabled } from '../../../hooks/useLoyaltyEnabled';
import { errorMessage } from '../../../lib/errors';
import { activeFilters, EMPTY_DRAFT, filterFromDraft, type FilterDraft } from '../../../lib/segments';
import StackSheet from '../../Shared/StackSheet';
import Button from '../../ui/Button';
import EmptyState from '../../ui/EmptyState';
import ErrorNotice from '../../ui/ErrorNotice';
import Spinner from '../../ui/Spinner';
import { inputClass } from '../../ui/classes';
import ClientSheet from '../ClientSheet';
import ClientFilters from './ClientFilters';
import ClientRowItem from './ClientRowItem';
import SegmentSheet from './SegmentSheet';

/** Clients tab: the list with search and filters, a records export, and "save these filters as a segment". */
export default function ClientsTab() {
  const [query, setQuery] = useState('');
  const [debounced, setDebounced] = useState('');
  const [draft, setDraft] = useState<FilterDraft>(EMPTY_DRAFT);
  const [filtering, setFiltering] = useState(false);
  const [saving, setSaving] = useState(false);
  const [selected, setSelected] = useState<string | null>(null);
  const [exporting, setExporting] = useState(false);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => setDebounced(query.trim()), 250);
    return () => window.clearTimeout(timer);
  }, [query]);

  const filter = useMemo(() => filterFromDraft(draft), [draft]);
  const active = activeFilters(filter);
  const rows = useAsync(() => listClientRows(filter, debounced), `client-rows:${JSON.stringify(filter)}:${debounced}`);
  const services = useAsync(listServices, 'owner-services');
  const groups = useAsync(listGroups, 'owner-groups');
  const loyaltyEnabled = useLoyaltyEnabled();
  const serviceList = (services.data ?? []).filter((s) => s.active);
  const groupList = groups.data ?? [];

  const downloadRecords = async () => {
    setExporting(true);
    setNotice(null);
    try {
      const { fileName } = await exportClients(filter, debounced, 'RECORDS');
      setNotice(`Saved ${fileName}. This list is for your own records, not for marketing.`);
    } catch (err) {
      setNotice(errorMessage(err));
    } finally {
      setExporting(false);
    }
  };

  return (
    <div className="mx-auto w-full max-w-5xl">
      <div className="flex gap-2 border-b border-hud-border px-4 py-3">
        <div className="relative min-w-0 flex-1">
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
        <Button variant={active > 0 ? 'primary' : 'soft'} onClick={() => setFiltering(true)} aria-label="Filters">
          <span className="material-symbols-outlined text-[20px]">filter_list</span>
          <span className="hidden sm:inline">Filters</span>
          {active > 0 && <span className="rounded-full bg-on-brand/20 px-1.5 text-[12px]">{active}</span>}
        </Button>
      </div>

      <div className="flex flex-wrap items-center gap-2 border-b border-hud-border px-4 py-2.5">
        <span className="mr-auto text-[13px] text-text-dimmed" aria-live="polite">
          {rows.data ? `${rows.data.length} ${rows.data.length === 1 ? 'client' : 'clients'}` : 'Loading…'}
        </span>
        {active > 0 && (
          <Button small variant="soft" onClick={() => setSaving(true)}>
            <span className="material-symbols-outlined text-[18px]">bookmark_add</span>
            Save as segment
          </Button>
        )}
        <Button small variant="soft" disabled={exporting || !rows.data?.length} onClick={downloadRecords}>
          <span className="material-symbols-outlined text-[18px]">download</span>
          Export CSV
        </Button>
      </div>
      <p className="border-b border-hud-border px-4 py-2 text-[12px] text-text-dimmed">
        Export is for your own records and not for marketing. For a mailing, use a segment under Campaigns: it only includes clients who agreed to hear from you.
      </p>
      {notice && <p className="border-b border-hud-border bg-sunken px-4 py-2 text-[13px]" role="status">{notice}</p>}

      {rows.error && <ErrorNotice message={rows.error} onRetry={rows.reload} />}
      {rows.loading && !rows.data && <Spinner />}
      {rows.data && rows.data.length === 0 && (
        <EmptyState icon="group" title={query || active > 0 ? 'No clients found' : 'No clients yet'}>
          {query || active > 0 ? 'Try other filters or another name.' : 'Clients appear here after their first booking.'}
        </EmptyState>
      )}
      {rows.data && rows.data.length > 0 && (
        <div className="hidden grid-cols-[minmax(0,1.3fr)_minmax(0,0.8fr)_minmax(0,1.4fr)_7rem_1.25rem] gap-3 border-b border-hud-border px-4 py-2 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed md:grid">
          <span>Client</span>
          <span>Group</span>
          <span>Services done</span>
          <span>Last visit</span>
          <span />
        </div>
      )}
      <ul>
        {rows.data?.map((row) => (
          <ClientRowItem key={row.id} row={row} groups={groupList} showPoints={loyaltyEnabled} onOpen={() => setSelected(row.id)} />
        ))}
      </ul>

      {filtering && (
        <StackSheet
          title="Filters"
          subtitle={`${rows.data?.length ?? 0} ${rows.data?.length === 1 ? 'client matches' : 'clients match'}`}
          actions={
            active > 0 ? (
              <Button small variant="ghost" onClick={() => setDraft(EMPTY_DRAFT)}>
                Clear all
              </Button>
            ) : undefined
          }
          onClose={() => setFiltering(false)}
        >
          <div className="px-4 pb-4 pt-4">
            <ClientFilters draft={draft} onChange={setDraft} services={serviceList} groups={groupList} loyaltyEnabled={loyaltyEnabled} />
            <Button block className="mt-5" onClick={() => setFiltering(false)}>
              Show {rows.data?.length ?? ''} {rows.data?.length === 1 ? 'client' : 'clients'}
            </Button>
          </div>
        </StackSheet>
      )}
      {saving && (
        <SegmentSheet
          initialDraft={draft}
          services={serviceList}
          groups={groupList}
          onClose={() => setSaving(false)}
          onSaved={() => setSaving(false)}
        />
      )}
      {selected && <ClientSheet clientId={selected} onClose={() => setSelected(null)} onChanged={rows.reload} />}
    </div>
  );
}
