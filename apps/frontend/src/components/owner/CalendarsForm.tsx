import { useState } from 'react';
import { createCalendar, listCalendars, updateCalendar } from '../../api/owner';
import type { Calendar } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import EmptyState from '../ui/EmptyState';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';

const COLORS = ['#a8578f', '#d8a0c8', '#e11d48', '#c2410c', '#d97706', '#16a34a', '#0891b2', '#2563eb', '#7c3aed'];

function CalendarSheet({ calendar, onClose, onSaved }: { calendar?: Calendar; onClose: () => void; onSaved: () => void }) {
  const [name, setName] = useState(calendar?.name ?? '');
  const [color, setColor] = useState(calendar?.color ?? COLORS[1]);
  const [active, setActive] = useState(calendar?.active ?? true);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    if (!name.trim()) return setError('Please give the calendar a name.');
    setBusy(true);
    setError(null);
    try {
      if (calendar) await updateCalendar(calendar.id, name.trim(), color, active);
      else await createCalendar(name.trim(), color);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet title={calendar ? 'Edit calendar' : 'New calendar'} subtitle={calendar?.name} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Field label="Name" hint="For example the place or the person whose diary this is.">
          <input className={inputClass} value={name} onChange={(e) => setName(e.target.value)} maxLength={120} autoFocus={!calendar} />
        </Field>
        <div>
          <SectionLabel className="mb-2">Color</SectionLabel>
          <div className="flex flex-wrap gap-2.5">
            {COLORS.map((c) => (
              <button
                key={c}
                type="button"
                aria-label={`Color ${c}`}
                aria-pressed={c === color}
                onClick={() => setColor(c)}
                className={`h-8 w-8 rounded-full ring-offset-2 ring-offset-[var(--bg-elevated)] ${c === color ? 'ring-2 ring-text-main' : ''}`}
                style={{ backgroundColor: c }}
              />
            ))}
          </div>
        </div>
        {calendar && (
          <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
            <div>
              <div className="text-[14px] font-semibold">In use</div>
              <div className="text-[12px] text-text-dimmed">Archive a calendar once no group books into it.</div>
            </div>
            <Toggle checked={active} onChange={setActive} label="In use" />
          </div>
        )}
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? 'Saving…' : 'Save calendar'}
        </Button>
      </div>
    </StackSheet>
  );
}

/** Settings > Calendars. Appointments in one calendar can never overlap; groups choose which calendar they book into. */
export default function CalendarsForm() {
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const [editing, setEditing] = useState<Calendar | 'new' | null>(null);

  return (
    <div className="mx-auto w-full max-w-2xl px-4 py-4 pb-8">
      <div className="flex items-start justify-between gap-3">
        <p className="text-[13px] text-text-dimmed">
          A calendar is one diary. Groups that share a calendar block each other&apos;s times; groups on different calendars can be booked at the same time.
        </p>
        <Button small variant="soft" onClick={() => setEditing('new')}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Add
        </Button>
      </div>
      {calendars.error && <ErrorNotice message={calendars.error} onRetry={calendars.reload} />}
      {calendars.loading && !calendars.data && <Spinner />}
      {calendars.data && calendars.data.length === 0 && <EmptyState icon="calendar_month" title="No calendars">Add your first calendar.</EmptyState>}
      <ul className="mt-3 divide-y divide-hud-border overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
        {(calendars.data ?? []).map((calendar) => (
          <li key={calendar.id}>
            <button type="button" onClick={() => setEditing(calendar)} className="flex w-full items-center gap-3 px-4 py-3 text-left hover:bg-hover">
              <span className="h-9 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: calendar.color }} aria-hidden />
              <span className={`min-w-0 flex-1 ${calendar.active ? '' : 'opacity-55'}`}>
                <span className="block truncate text-[15px] font-semibold">
                  {calendar.name}
                  {!calendar.active && ' (archived)'}
                </span>
                <span className="block truncate text-[12px] text-text-dimmed">
                  {calendar.groups.length === 0 ? 'No group books here yet' : calendar.groups.map((g) => g.name).join(', ')}
                </span>
              </span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </button>
          </li>
        ))}
      </ul>
      {editing && (
        <CalendarSheet
          calendar={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(null)}
          onSaved={() => {
            setEditing(null);
            calendars.reload();
          }}
        />
      )}
    </div>
  );
}
