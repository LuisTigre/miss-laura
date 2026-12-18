import { useEffect, useState } from 'react';
import { getGroupSlots, saveGroupSlots } from '../../api/owner';
import type { SlotTime } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES } from '../../lib/weekdays';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import TimeField from '../ui/TimeField';
import { confirmDialog } from '../Shared/confirmDialog';

interface Range {
  /** The saved slot's id, so a change keeps the groups' restrictions on it. */
  id?: string;
  startTime: string;
  endTime: string;
}

type Week = Range[][];

const toMinutes = (time: string) => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5));
const toTime = (minutes: number) => `${String(Math.floor(minutes / 60)).padStart(2, '0')}:${String(minutes % 60).padStart(2, '0')}`;

function toWeek(slots: SlotTime[]): Week {
  const week: Week = Array.from({ length: 7 }, () => []);
  for (const s of slots) week[s.dayOfWeek - 1].push({ id: s.id, startTime: s.startTime.slice(0, 5), endTime: s.endTime.slice(0, 5) });
  return week.map((day) => day.sort((a, b) => a.startTime.localeCompare(b.startTime)));
}

function fromWeek(week: Week): SlotTime[] {
  return week.flatMap((day, i) => day.map((r) => ({ id: r.id, dayOfWeek: i + 1, startTime: r.startTime, endTime: r.endTime })));
}

/** "6 h", "4 h 30 min": how long some minutes last. */
function hours(minutes: number): string {
  if (minutes <= 0) return '';
  const h = Math.floor(minutes / 60);
  const m = minutes % 60;
  return [h ? `${h} h` : '', m ? `${m} min` : ''].filter(Boolean).join(' ');
}

const minutesOf = (range: Range) => toMinutes(range.endTime) - toMinutes(range.startTime);

/** The next slot starts where the day's latest slot ends and lasts as long, without passing 23:45. */
function nextSlot(ranges: Range[]): Range {
  if (ranges.length === 0) return { startTime: '10:00', endTime: '16:00' };
  const last = ranges.reduce((a, b) => (b.endTime > a.endTime ? b : a));
  const start = Math.min(toMinutes(last.endTime), 23 * 60 + 30);
  const span = Math.max(minutesOf(last), 15);
  return { startTime: toTime(start), endTime: toTime(Math.min(start + span, 23 * 60 + 45)) };
}

/** The problem with a day's slots, or null: each must end after it starts and none may overlap another. */
function dayProblem(ranges: Range[]): string | null {
  const sorted = [...ranges].sort((a, b) => a.startTime.localeCompare(b.startTime));
  for (let i = 0; i < sorted.length; i++) {
    if (sorted[i].endTime <= sorted[i].startTime) return 'each time slot must end after it starts.';
    if (i > 0 && sorted[i].startTime < sorted[i - 1].endTime) return 'two time slots overlap.';
  }
  return null;
}

/** Whether this slot ends before it starts or overlaps another slot of the day. */
function isBad(ranges: Range[], i: number): boolean {
  const r = ranges[i];
  if (r.endTime <= r.startTime) return true;
  return ranges.some((o, j) => j !== i && r.startTime < o.endTime && o.startTime < r.endTime);
}

/**
 * The Default group's weekly time slots, which every other group follows. Each slot is a range (for example
 * 10:00 – 16:00): a client picks a slot and her booking holds the whole range on the calendar.
 */
export default function WeeklySlots({ groupId }: { groupId: string }) {
  const loaded = useAsync(() => getGroupSlots(groupId), `slots-week:${groupId}`);
  const [week, setWeek] = useState<Week | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [justSaved, setJustSaved] = useState(false);

  useEffect(() => {
    if (loaded.data) {
      const w = toWeek(loaded.data);
      // Load the server's time slots into the editor once they arrive.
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
    setError(null);
  };
  /** Monday's slots on every day. Monday keeps its own slots; the other days get new ones. */
  const copyMonday = async () => {
    const ok = await confirmDialog({
      title: "Repeat Monday's slots on all days?",
      message: "Every other day gets Monday's time slots in place of its own. Nothing changes for clients until you save.",
      confirmLabel: 'Repeat to all',
      danger: false,
    });
    if (!ok) return;
    setWeek(week.map((ranges, day) => (day === 0 ? ranges : week[0].map((r) => ({ startTime: r.startTime, endTime: r.endTime })))));
    setJustSaved(false);
    setError(null);
  };
  const dirty = JSON.stringify(week) !== saved;

  const save = async () => {
    for (let d = 0; d < 7; d++) {
      const problem = dayProblem(week[d]);
      if (problem) return setError(`${DAY_NAMES[d]}: ${problem}`);
    }
    setBusy(true);
    setError(null);
    try {
      const result = toWeek(await saveGroupSlots(groupId, fromWeek(week)));
      setWeek(result);
      setSaved(JSON.stringify(result));
      setJustSaved(true);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const empty = week.every((ranges) => ranges.length === 0);
  const clearAll = async () => {
    const ok = await confirmDialog({
      title: 'Clear all time slots?',
      message: 'This removes every time slot of the week for this group. Nothing changes for clients until you save.',
      confirmLabel: 'Clear all',
    });
    if (!ok) return;
    setWeek(week.map(() => []));
    setJustSaved(false);
    setError(null);
  };

  return (
    <div>
      <div className="flex justify-end px-4 pb-2">
        <button
          type="button"
          onClick={clearAll}
          disabled={empty}
          className="flex h-9 items-center gap-1 rounded-full px-3 text-[13px] font-semibold text-danger hover:bg-danger/10 disabled:opacity-40 disabled:hover:bg-transparent"
          aria-label="Clear all time slots of the week"
        >
          <span className="material-symbols-outlined text-[18px]">delete_sweep</span>
          Clear all
        </button>
      </div>
      <ul className="divide-y divide-hud-border border-y border-hud-border">
        {week.map((ranges, day) => {
          const problem = dayProblem(ranges);
          const total = ranges.reduce((sum, r) => sum + Math.max(minutesOf(r), 0), 0);
          return (
            <li key={DAY_NAMES[day]} className="px-4 pb-3 pt-2.5">
              <div className="flex min-h-9 items-center justify-between gap-2">
                <div className="min-w-0">
                  <p className="text-[15px] font-bold leading-tight">{DAY_NAMES[day]}</p>
                  <p className="text-[12px] text-text-dimmed">
                    {ranges.length === 0
                      ? 'Closed'
                      : `${ranges.length} ${ranges.length === 1 ? 'slot' : 'slots'}${total ? ` · ${hours(total)}` : ''}`}
                  </p>
                </div>
                <div className="flex shrink-0 items-center">
                  {day === 0 && ranges.length > 0 && (
                    <button
                      type="button"
                      onClick={copyMonday}
                      aria-label="Repeat Monday's time slots on every day"
                      className="flex h-9 items-center gap-1 rounded-full px-3 text-[13px] font-semibold text-brand hover:bg-hover"
                    >
                      <span className="material-symbols-outlined text-[18px]">repeat</span>
                      Repeat to all
                    </button>
                  )}
                  <button
                    type="button"
                    onClick={() => update(day, [...ranges, nextSlot(ranges)])}
                    className="flex h-9 items-center gap-1 rounded-full px-3 text-[13px] font-semibold text-brand hover:bg-hover"
                    aria-label={`Add a time slot on ${DAY_NAMES[day]}`}
                  >
                    <span className="material-symbols-outlined text-[18px]">add</span>
                    Add
                  </button>
                </div>
              </div>
              {ranges.length > 0 && (
                <div className="mt-2 flex flex-col gap-1.5">
                  {ranges.map((range, i) => (
                    <div
                      key={i}
                      className={`flex h-12 items-center gap-1 rounded-xl border bg-sunken pl-2 pr-1 ${
                        isBad(ranges, i) ? 'border-danger/60' : 'border-hud-border'
                      }`}
                    >
                      <TimeField
                        bare
                        label={`${DAY_NAMES[day]} slot ${i + 1} starts`}
                        value={range.startTime}
                        onChange={(v) => update(day, ranges.map((r, j) => (j === i ? { ...r, startTime: v } : r)))}
                      />
                      <span className="text-text-dimmed">–</span>
                      <TimeField
                        bare
                        label={`${DAY_NAMES[day]} slot ${i + 1} ends`}
                        value={range.endTime}
                        onChange={(v) => update(day, ranges.map((r, j) => (j === i ? { ...r, endTime: v } : r)))}
                      />
                      {hours(minutesOf(range)) && (
                        <span className="ml-auto shrink-0 rounded-full bg-brand/15 px-2 py-0.5 text-[11px] font-bold text-brand">
                          {hours(minutesOf(range))}
                        </span>
                      )}
                      <button
                        type="button"
                        aria-label={`Remove time slot ${range.startTime} – ${range.endTime} on ${DAY_NAMES[day]}`}
                        onClick={() => update(day, ranges.filter((_, j) => j !== i))}
                        className={`${hours(minutesOf(range)) ? '' : 'ml-auto '}flex h-9 w-9 shrink-0 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-danger`}
                      >
                        <span className="material-symbols-outlined text-[18px]">close</span>
                      </button>
                    </div>
                  ))}
                </div>
              )}
              {problem && <p className="mt-2 text-[12px] font-semibold text-danger">Fix this: {problem}</p>}
            </li>
          );
        })}
      </ul>
      <div className="space-y-3 px-4 py-4">
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        {dirty && empty && <p className="text-center text-[13px] text-text-dimmed">All time slots cleared. Save to confirm, or leave the page to keep them.</p>}
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">Time slots saved.</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? 'Saving…' : 'Save time slots'}
        </Button>
      </div>
    </div>
  );
}
