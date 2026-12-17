import { useState } from 'react';
import { createPersonalLink } from '../../api/owner';
import type { Client, Group, OwnerService } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { todayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import { inputClass } from '../ui/classes';
import StartTimeChips from './StartTimeChips';

const VALID_FOR = [
  { value: '24', label: '1 day' },
  { value: '72', label: '3 days' },
  { value: '168', label: '1 week' },
  { value: '720', label: '30 days' },
  { value: '', label: 'No expiry' },
];

interface ExtraDate {
  date: string;
  times: string[];
}

/** A link made for one client: her details are filled in, it can expire, and it can offer extra start times. */
export default function PersonalLinkSheet({
  client,
  groups,
  services,
  level = 1,
  onClose,
  onCreated,
}: {
  client: Client;
  groups: Group[];
  services: OwnerService[];
  level?: number;
  onClose: () => void;
  onCreated: () => void;
}) {
  const active = groups.filter((g) => g.active);
  const [groupId, setGroupId] = useState(client.groupId && active.some((g) => g.id === client.groupId) ? client.groupId : (active[0]?.id ?? ''));
  const [validFor, setValidFor] = useState('168');
  const [maxBookings, setMaxBookings] = useState('1');
  const [note, setNote] = useState('');
  const [picked, setPicked] = useState<Set<string>>(new Set());
  const [extra, setExtra] = useState<ExtraDate[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const group = active.find((g) => g.id === groupId);
  const offered = services.filter((s) => s.active && group?.services.some((r) => r.serviceId === s.id));

  const toggle = (id: string) => {
    const next = new Set(picked);
    if (next.has(id)) next.delete(id);
    else next.add(id);
    setPicked(next);
  };

  const save = async () => {
    if (!groupId) return setError('Choose a group first.');
    const max = maxBookings.trim() === '' ? undefined : Number(maxBookings);
    if (max !== undefined && (!Number.isInteger(max) || max < 1)) return setError('The booking limit must be 1 or more.');
    const startTimes: Record<string, string[]> = {};
    for (const e of extra) {
      if (e.times.length === 0) return setError('Each extra date needs at least one start time.');
      startTimes[e.date] = e.times;
    }
    setBusy(true);
    setError(null);
    try {
      await createPersonalLink({
        groupId,
        clientId: client.id,
        expiresInHours: validFor === '' ? undefined : Number(validFor),
        maxBookings: max,
        serviceIds: [...picked],
        note: note.trim() || undefined,
        startTimes: Object.keys(startTimes).length > 0 ? startTimes : undefined,
      });
      onCreated();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title="Personal link" subtitle={client.fullName} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Field label="Group" hint="Decides the services, prices and times she sees.">
          <select className={inputClass} value={groupId} onChange={(e) => setGroupId(e.target.value)}>
            {active.map((g) => (
              <option key={g.id} value={g.id}>
                {g.name}
              </option>
            ))}
          </select>
        </Field>
        <div className="grid grid-cols-2 gap-3">
          <Field label="Works for">
            <select className={inputClass} value={validFor} onChange={(e) => setValidFor(e.target.value)}>
              {VALID_FOR.map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Booking limit">
            <input className={inputClass} inputMode="numeric" value={maxBookings} onChange={(e) => setMaxBookings(e.target.value.replace(/\D/g, ''))} placeholder="no limit" />
          </Field>
        </div>

        {offered.length > 0 && (
          <div>
            <SectionLabel className="mb-2">Services</SectionLabel>
            <p className="mb-2 text-[12px] text-text-dimmed">None ticked means every service of the group.</p>
            <div className="space-y-1.5">
              {offered.map((s) => (
                <label key={s.id} className="flex items-center gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[14px] font-semibold">
                  <input type="checkbox" className="h-4 w-4 accent-[var(--brand)]" checked={picked.has(s.id)} onChange={() => toggle(s.id)} />
                  {s.name}
                </label>
              ))}
            </div>
          </div>
        )}

        <div>
          <SectionLabel className="mb-2">Extra start times for her</SectionLabel>
          <p className="mb-2 text-[12px] text-text-dimmed">On these dates she sees only the times below, instead of the group&apos;s usual ones.</p>
          <div className="space-y-3">
            {extra.map((e, i) => (
              <div key={i} className="rounded-xl border border-hud-border bg-sunken p-3">
                <div className="mb-2 flex items-center gap-2">
                  <input
                    type="date"
                    aria-label="Extra date"
                    className={`${inputClass} py-2`}
                    value={e.date}
                    min={todayKey()}
                    onChange={(ev) => setExtra(extra.map((x, j) => (j === i ? { ...x, date: ev.target.value } : x)))}
                  />
                  <button
                    type="button"
                    aria-label="Remove this date"
                    onClick={() => setExtra(extra.filter((_, j) => j !== i))}
                    className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-danger"
                  >
                    <span className="material-symbols-outlined text-[20px]">delete</span>
                  </button>
                </div>
                <StartTimeChips times={e.times} label={e.date} onChange={(times) => setExtra(extra.map((x, j) => (j === i ? { ...x, times } : x)))} />
              </div>
            ))}
          </div>
          <Button small variant="soft" className="mt-2" onClick={() => setExtra([...extra, { date: todayKey(), times: [] }])}>
            <span className="material-symbols-outlined text-[18px]">add</span>
            Add a date
          </Button>
        </div>

        <Field label="Note (only you see it)">
          <input className={inputClass} value={note} onChange={(e) => setNote(e.target.value)} maxLength={200} />
        </Field>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy || !groupId} onClick={save}>
          {busy ? 'Creating…' : 'Create link'}
        </Button>
      </div>
    </StackSheet>
  );
}
