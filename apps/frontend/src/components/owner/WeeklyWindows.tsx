import { useEffect, useState } from 'react';
import { getGroupWindows, saveGroupWindows } from '../../api/owner';
import type { HoursRange } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES } from '../../lib/weekdays';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';
import DayMenu from './DayMenu';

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

/** The open windows of a group: services that are not on fixed start times fit anywhere inside them. */
export default function WeeklyWindows({ groupId }: { groupId: string }) {
  const loaded = useAsync(() => getGroupWindows(groupId), `windows:${groupId}`);
  const [week, setWeek] = useState<Week | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [justSaved, setJustSaved] = useState(false);

  useEffect(() => {
    if (loaded.data) {
      const w = toWeek(loaded.data);
      // Load the server's windows into the editor once they arrive.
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
      const result = toWeek(await saveGroupWindows(groupId, fromWeek(week)));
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
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">Open windows saved.</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? 'Saving…' : 'Save open windows'}
        </Button>
      </div>
    </div>
  );
}
