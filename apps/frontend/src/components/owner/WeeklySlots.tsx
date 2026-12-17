import { useEffect, useState } from 'react';
import { getGroupSlots, saveGroupSlots } from '../../api/owner';
import type { SlotTime } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES } from '../../lib/weekdays';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import DayMenu from './DayMenu';
import StartTimeChips from './StartTimeChips';

type Week = string[][];

function toWeek(slots: SlotTime[]): Week {
  const week: Week = Array.from({ length: 7 }, () => []);
  for (const s of slots) week[s.dayOfWeek - 1].push(s.startTime.slice(0, 5));
  return week.map((day) => [...new Set(day)].sort());
}

function fromWeek(week: Week): SlotTime[] {
  return week.flatMap((day, i) => day.map((startTime) => ({ dayOfWeek: i + 1, startTime })));
}

/** The weekly fixed start times of a group, for services that start only at set times (for example 09:00 and 14:00). */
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
      // Load the server's start times into the editor once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setWeek(w);
      setSaved(JSON.stringify(w));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!week) return <Spinner />;

  const update = (day: number, times: string[]) => {
    setWeek(week.map((t, i) => (i === day ? times : t)));
    setJustSaved(false);
  };
  const dirty = JSON.stringify(week) !== saved;

  const save = async () => {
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

  return (
    <div>
      <ul className="divide-y divide-hud-border border-y border-hud-border">
        {week.map((times, day) => (
          <li key={DAY_NAMES[day]} className="px-4 py-3">
            <div className="mb-2 flex items-center justify-between">
              <span className="text-[15px] font-bold">{DAY_NAMES[day]}</span>
              <DayMenu day={DAY_NAMES[day]} disabled={times.length === 0} onCopyToWeek={() => setWeek(week.map(() => [...times]))} />
            </div>
            <StartTimeChips times={times} label={DAY_NAMES[day]} onChange={(next) => update(day, next)} />
          </li>
        ))}
      </ul>
      <div className="space-y-3 px-4 py-4">
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">Start times saved.</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? 'Saving…' : 'Save start times'}
        </Button>
      </div>
    </div>
  );
}
