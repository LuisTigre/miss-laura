import { useEffect, useMemo, useState } from 'react';
import { createSegment, deleteSegment, exportClients, exportSegment, listClientRows, previewSegment, updateSegment } from '../../../api/owner';
import type { ExportPurpose, Group, OwnerService, Segment } from '../../../api/types';
import { useAsync } from '../../../hooks/useAsync';
import { errorMessage } from '../../../lib/errors';
import { draftFromFilter, EMPTY_DRAFT, filterFromDraft, type FilterDraft } from '../../../lib/segments';
import StackSheet from '../../Shared/StackSheet';
import { confirmDialog } from '../../Shared/confirmDialog';
import Button from '../../ui/Button';
import Field from '../../ui/Field';
import SectionLabel from '../../ui/SectionLabel';
import { inputClass } from '../../ui/classes';
import ClientFilters from './ClientFilters';
import { useLoyaltyEnabled } from '../../../hooks/useLoyaltyEnabled';

interface SegmentSheetProps {
  /** Editing this segment; a new one when absent. */
  segment?: Segment;
  /** Filters to start from when saving the Clients page's current filters. */
  initialDraft?: FilterDraft;
  services: OwnerService[];
  groups: Group[];
  onClose: () => void;
  onSaved: () => void;
}

const PREVIEW_ROWS = 5;

/** Create or edit a saved filter: a name, the filters, a live count and the two kinds of CSV. */
export default function SegmentSheet({ segment, initialDraft, services, groups, onClose, onSaved }: SegmentSheetProps) {
  const loyaltyEnabled = useLoyaltyEnabled();
  const [name, setName] = useState(segment?.name ?? '');
  const [draft, setDraft] = useState<FilterDraft>(segment ? draftFromFilter(segment.filter) : (initialDraft ?? EMPTY_DRAFT));
  const [settled, setSettled] = useState(draft);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  useEffect(() => {
    const timer = window.setTimeout(() => setSettled(draft), 300);
    return () => window.clearTimeout(timer);
  }, [draft]);

  const filter = useMemo(() => filterFromDraft(draft), [draft]);
  const settledFilter = useMemo(() => filterFromDraft(settled), [settled]);
  const key = JSON.stringify(settledFilter);
  const counts = useAsync(() => previewSegment(settledFilter), `segment-count:${key}`);
  const people = useAsync(() => listClientRows(settledFilter, ''), `segment-people:${key}`);
  const dirty = !segment || JSON.stringify(filter) !== JSON.stringify(segment.filter);

  const save = async () => {
    if (!name.trim()) return setError('Give the segment a name.');
    setBusy(true);
    setError(null);
    try {
      if (segment) await updateSegment(segment.id, name.trim(), filter);
      else await createSegment(name.trim(), filter);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!segment) return;
    if (!(await confirmDialog({ title: `Delete “${segment.name}”?`, message: 'Only the saved filter is deleted. No clients are touched.' }))) return;
    setBusy(true);
    try {
      await deleteSegment(segment.id);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const download = async (purpose: ExportPurpose) => {
    setBusy(true);
    setError(null);
    setNotice(null);
    try {
      const { fileName } =
        segment && !dirty ? await exportSegment(segment.id, purpose) : await exportClients(filter, '', purpose);
      setNotice(purpose === 'CAMPAIGN' ? `Saved ${fileName} with the clients who agreed to hear from you.` : `Saved ${fileName}. This list is for your own records, not for marketing.`);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const everyone = counts.data?.count;
  const agreed = counts.data?.campaignCount;
  const shown = people.data?.slice(0, PREVIEW_ROWS) ?? [];

  return (
    <StackSheet title={segment ? 'Edit segment' : 'New segment'} subtitle={segment?.name} onClose={onClose}>
      <div className="space-y-5 px-4 pb-6 pt-4">
        <Field label="Name">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={80} placeholder="e.g. Knotless, not seen for 3 months" autoFocus={!segment} />
        </Field>

        <section aria-label="Who matches" className="rounded-2xl border border-hud-border bg-card-bg p-4">
          <div className="flex items-end gap-6" aria-live="polite">
            <div>
              <div className="font-display text-[28px] font-bold leading-none">{everyone ?? '…'}</div>
              <div className="mt-1 text-[12px] text-text-dimmed">{everyone === 1 ? 'client matches' : 'clients match'}</div>
            </div>
            <div>
              <div className="font-display text-[28px] font-bold leading-none text-success">{agreed ?? '…'}</div>
              <div className="mt-1 text-[12px] text-text-dimmed">agreed to marketing</div>
            </div>
          </div>
          {shown.length > 0 && (
            <ul className="mt-3 space-y-1 border-t border-hud-border pt-3 text-[13px]">
              {shown.map((row) => (
                <li key={row.id} className="flex items-center gap-1.5">
                  <span className="truncate">{row.fullName}</span>
                  {row.marketingConsent && <span className="material-symbols-outlined text-[15px] text-success" aria-label="Agreed to marketing">campaign</span>}
                </li>
              ))}
              {people.data && people.data.length > PREVIEW_ROWS && <li className="text-text-dimmed">and {people.data.length - PREVIEW_ROWS} more</li>}
            </ul>
          )}
        </section>

        <ClientFilters draft={draft} onChange={setDraft} services={services} groups={groups} loyaltyEnabled={loyaltyEnabled || draft.minPoints !== '' || draft.maxPoints !== ''} />

        <section aria-label="Downloads" className="space-y-2">
          <SectionLabel>Download</SectionLabel>
          <Button block disabled={busy || !agreed} onClick={() => download('CAMPAIGN')}>
            <span className="material-symbols-outlined text-[20px]">campaign</span>
            Campaign list ({agreed ?? 0} who agreed)
          </Button>
          <Button block variant="soft" disabled={busy || !everyone} onClick={() => download('RECORDS')}>
            <span className="material-symbols-outlined text-[20px]">download</span>
            Everyone, for my records ({everyone ?? 0})
          </Button>
          <p className="text-[12px] text-text-dimmed">
            The campaign list never includes clients who did not agree. The records list is not for marketing.
            {segment && dirty ? ' Your unsaved filters are used.' : ''}
          </p>
        </section>

        {notice && <p role="status" className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px]">{notice}</p>}
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <div className="flex gap-2">
          <Button className="flex-1" disabled={busy} onClick={save}>
            {segment ? 'Save changes' : 'Save segment'}
          </Button>
          {segment && (
            <Button variant="danger" disabled={busy} onClick={remove} aria-label="Delete segment">
              <span className="material-symbols-outlined text-[20px]">delete</span>
            </Button>
          )}
        </div>
      </div>
    </StackSheet>
  );
}
