import { useEffect, useRef, useState } from 'react';
import { getWeeklyHours, listTimeBlocks, saveWeeklyHours } from '../../api/owner';
import type { HoursRange, TimeBlock } from '../../api/types';
import BlockSheet from '../../components/owner/BlockSheet';
import TimeBlockSheet from '../../components/owner/TimeBlockSheet';
import { describeBlock } from '../../lib/blocks';
import Button from '../../components/ui/Button';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import SectionLabel from '../../components/ui/SectionLabel';
import Spinner from '../../components/ui/Spinner';
import { inputClass } from '../../components/ui/classes';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { addDays, dayStart, todayKey } from '../../lib/time';

const DAY_NAMES = ['Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday', 'Sunday'];

interface Range {
  startTime: string;
  endTime: string;
}

type Week = Range[][];

function toWeek(ranges: HoursRange[]): Week {
  const week: Week = Array.from({ length: 7 }, () => []);
  for (const r of ranges) {
    week[r.dayOfWeek - 1].push({ startTime: r.startTime.slice(0, 5), endTime: r.endTime.slice(0, 5) });
  }
  return week.map((day) => day.sort((a, b) => a.startTime.localeCompare(b.startTime)));
}

function fromWeek(week: Week): HoursRange[] {
  return week.flatMap((day, i) => day.map((r) => ({ dayOfWeek: i + 1, startTime: r.startTime, endTime: r.endTime })));
}

function DayMenu({ day, disabled, onCopyToWeek }: { day: string; disabled: boolean; onCopyToWeek: () => void }) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent | KeyboardEvent) => {
      if (e instanceof KeyboardEvent ? e.key === 'Escape' : !ref.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', close);
    document.addEventListener('keydown', close);
    return () => {
      document.removeEventListener('mousedown', close);
      document.removeEventListener('keydown', close);
    };
  }, [open]);

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        onClick={() => setOpen(!open)}
        className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover"
        aria-label={`More options for ${day}`}
        aria-haspopup="menu"
        aria-expanded={open}
        title="More options"
      >
        <span className="material-symbols-outlined text-[20px]">more_horiz</span>
      </button>
      {open && (
        <div role="menu" className="absolute right-0 top-full z-10 mt-1 min-w-[10rem] rounded-xl border border-hud-border bg-card-bg py-1 shadow-lg">
          <button
            type="button"
            role="menuitem"
            disabled={disabled}
            onClick={() => {
              setOpen(false);
              onCopyToWeek();
            }}
            className="flex w-full items-center gap-2 px-3 py-2 text-left text-[14px] font-semibold hover:bg-hover disabled:opacity-50"
          >
            <span className="material-symbols-outlined text-[18px]">content_copy</span>
            To all week
          </button>
        </div>
      )}
    </div>
  );
}

function WeeklyHours() {
  const loaded = useAsync(getWeeklyHours, 'weekly-hours');
  const [week, setWeek] = useState<Week | null>(null);
  const [saved, setSaved] = useState<string>('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [justSaved, setJustSaved] = useState(false);

  useEffect(() => {
    if (loaded.data) {
      const w = toWeek(loaded.data);
      // Load the server's hours into the editor once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setWeek(w);
      setSaved(JSON.stringify(w));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!week) return <Spinner />;

  const update = (day: number, ranges: Range[]) => {
    setWeek(week.map((r, i) => (i === day ? ranges : r)));
    setJustSaved(false);
  };
  const copyToWeek = (day: number) => {
    setWeek(week.map(() => week[day].map((r) => ({ ...r }))));
    setJustSaved(false);
  };
  const dirty = JSON.stringify(week) !== saved;

  const save = async () => {
    for (let d = 0; d < 7; d++) {
      for (const r of week[d]) {
        if (!r.startTime || !r.endTime || r.endTime <= r.startTime) return setError(`${DAY_NAMES[d]}: each range must end after it starts.`);
      }
    }
    setBusy(true);
    setError(null);
    try {
      const result = toWeek(await saveWeeklyHours(fromWeek(week)));
      setWeek(result);
      setSaved(JSON.stringify(result));
      setJustSaved(true);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <ul className="divide-y divide-hud-border border-y border-hud-border">
        {week.map((ranges, day) => (
          <li key={DAY_NAMES[day]} className="px-4 py-3">
            <div className="flex items-center justify-between">
              <span className="text-[15px] font-bold">{DAY_NAMES[day]}</span>
              <div className="flex items-center gap-1">
                {ranges.length === 0 && <span className="mr-1 text-[13px] text-text-dimmed">Closed</span>}
                <button
                  type="button"
                  onClick={() => update(day, [...ranges, ranges.length ? { startTime: ranges[ranges.length - 1].endTime, endTime: '18:00' } : { startTime: '09:00', endTime: '17:00' }])}
                  className="flex h-9 items-center gap-1 rounded-full px-3 text-[13px] font-semibold text-brand hover:bg-hover"
                  aria-label={`Add hours on ${DAY_NAMES[day]}`}
                >
                  <span className="material-symbols-outlined text-[18px]">add</span>
                  {ranges.length === 0 ? 'Open' : 'Add range'}
                </button>
                <DayMenu day={DAY_NAMES[day]} disabled={ranges.length === 0} onCopyToWeek={() => copyToWeek(day)} />
              </div>
            </div>
            {ranges.map((range, i) => (
              <div key={i} className="mt-2 flex items-center gap-2">
                <input
                  type="time"
                  step={900}
                  aria-label={`${DAY_NAMES[day]} opens`}
                  className={`${inputClass} py-2`}
                  value={range.startTime}
                  onChange={(e) => update(day, ranges.map((r, j) => (j === i ? { ...r, startTime: e.target.value } : r)))}
                />
                <span className="text-text-dimmed">–</span>
                <input
                  type="time"
                  step={900}
                  aria-label={`${DAY_NAMES[day]} closes`}
                  className={`${inputClass} py-2`}
                  value={range.endTime}
                  onChange={(e) => update(day, ranges.map((r, j) => (j === i ? { ...r, endTime: e.target.value } : r)))}
                />
                <button
                  type="button"
                  aria-label={`Remove range on ${DAY_NAMES[day]}`}
                  onClick={() => update(day, ranges.filter((_, j) => j !== i))}
                  className="flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-danger"
                >
                  <span className="material-symbols-outlined text-[20px]">delete</span>
                </button>
              </div>
            ))}
          </li>
        ))}
      </ul>
      <div className="space-y-3 px-4 py-4">
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">Working hours saved.</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? 'Saving…' : 'Save working hours'}
        </Button>
      </div>
    </div>
  );
}

export default function AvailabilityPage() {
  const blocks = useAsync(() => listTimeBlocks(dayStart(todayKey()), dayStart(addDays(todayKey(), 731))), 'time-blocks');
  const [adding, setAdding] = useState(false);
  const [selected, setSelected] = useState<TimeBlock | null>(null);

  useHeaderAction('Add time off', () => setAdding(true));

  return (
    <div className="mx-auto w-full max-w-3xl pb-6">
      <div className="px-4 pb-2 pt-4">
        <SectionLabel>Weekly working hours</SectionLabel>
        <p className="mt-1 text-[13px] text-text-dimmed">Clients can only book inside these hours. Add two ranges for a lunch break.</p>
      </div>
      <WeeklyHours />

      <div className="flex items-center justify-between px-4 pb-2 pt-6">
        <SectionLabel>Time off</SectionLabel>
        <Button small variant="soft" onClick={() => setAdding(true)}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Add time off
        </Button>
      </div>
      {blocks.error && <ErrorNotice message={blocks.error} onRetry={blocks.reload} />}
      {blocks.loading && !blocks.data && <Spinner />}
      {blocks.data && blocks.data.length === 0 && (
        <EmptyState icon="beach_access" title="No time off planned">
          Holidays and appointments elsewhere go here. Clients will not be able to book those times.
        </EmptyState>
      )}
      <ul className="border-t border-hud-border">
        {[...(blocks.data ?? [])]
          .sort((a, b) => a.startAt.localeCompare(b.startAt))
          .map((block) => (
            <li key={block.id}>
              <button
                type="button"
                onClick={() => setSelected(block)}
                className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3 text-left hover:bg-hover"
              >
                <span className="blocked-pattern h-9 w-1.5 shrink-0 rounded-full border border-hud-border" aria-hidden />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[14px] font-semibold">{describeBlock(block)}</span>
                  {block.reason && <span className="block truncate text-[12px] text-text-dimmed">{block.reason}</span>}
                </span>
                <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
              </button>
            </li>
          ))}
      </ul>

      {adding && (
        <BlockSheet
          onClose={() => setAdding(false)}
          onCreated={() => {
            setAdding(false);
            blocks.reload();
          }}
        />
      )}
      {selected && (
        <TimeBlockSheet
          block={selected}
          onClose={() => setSelected(null)}
          onDeleted={() => {
            setSelected(null);
            blocks.reload();
          }}
        />
      )}
    </div>
  );
}
