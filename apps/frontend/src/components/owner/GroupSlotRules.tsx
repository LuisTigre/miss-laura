import { useEffect, useState } from 'react';
import { getSlotRules, saveSlotRules } from '../../api/owner';
import type { DefaultSlot } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES } from '../../lib/weekdays';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import TimeField from '../ui/TimeField';
import Toggle from '../ui/Toggle';

interface Row {
  slotId: string;
  day: number;
  defaultStart: string;
  defaultEnd: string;
  enabled: boolean;
  start: string;
  end: string;
}

const hhmm = (t: string) => t.slice(0, 5);

function toRows(slots: DefaultSlot[]): Row[] {
  return slots.map((s) => ({
    slotId: s.slotId,
    day: s.dayOfWeek - 1,
    defaultStart: hhmm(s.defaultStartTime),
    defaultEnd: hhmm(s.defaultEndTime),
    enabled: s.enabled,
    start: hhmm(s.startTime),
    end: hhmm(s.endTime),
  }));
}

/** What is wrong with a row, or null: it must end after it starts and stay inside its Default slot. */
function rowProblem(r: Row): string | null {
  if (!r.enabled) return null;
  if (r.end <= r.start) return 'must end after it starts';
  if (r.start < r.defaultStart || r.end > r.defaultEnd) return `must stay inside ${r.defaultStart} – ${r.defaultEnd}`;
  return null;
}

/**
 * The time slots of a group other than Default: every Default slot, which the group can turn off or shorten, but
 * never move outside. When the Default slots change, the group follows.
 */
export default function GroupSlotRules({ groupId, groupName }: { groupId: string; groupName: string }) {
  const loaded = useAsync(() => getSlotRules(groupId), `slot-rules:${groupId}`);
  const [rows, setRows] = useState<Row[] | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [justSaved, setJustSaved] = useState(false);

  useEffect(() => {
    if (loaded.data) {
      const r = toRows(loaded.data);
      // Load the server's restrictions into the editor once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setRows(r);
      setSaved(JSON.stringify(r));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!rows) return <Spinner />;

  const change = (slotId: string, patch: Partial<Row>) => {
    setRows(rows.map((r) => (r.slotId === slotId ? { ...r, ...patch } : r)));
    setJustSaved(false);
    setError(null);
  };
  const setDay = (day: number, enabled: boolean) => {
    setRows(rows.map((r) => (r.day === day ? { ...r, enabled } : r)));
    setJustSaved(false);
    setError(null);
  };
  const dirty = JSON.stringify(rows) !== saved;

  const save = async () => {
    const bad = rows.find(rowProblem);
    if (bad) return setError(`${DAY_NAMES[bad.day]} ${bad.defaultStart} – ${bad.defaultEnd}: the slot ${rowProblem(bad)}.`);
    setBusy(true);
    setError(null);
    try {
      const result = toRows(
        await saveSlotRules(
          groupId,
          rows.map((r) => ({ slotId: r.slotId, enabled: r.enabled, startTime: r.enabled ? r.start : null, endTime: r.enabled ? r.end : null })),
        ),
      );
      setRows(result);
      setSaved(JSON.stringify(result));
      setJustSaved(true);
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
      return;
    }
    setBusy(false);
  };

  if (rows.length === 0) {
    return (
      <p className="px-4 py-3 text-[13px] text-text-dimmed">
        Default has no time slots yet. Add them on the Default group first: {groupName} follows them.
      </p>
    );
  }

  return (
    <div>
      <ul className="divide-y divide-hud-border border-y border-hud-border">
        {DAY_NAMES.map((dayName, day) => {
          const dayRows = rows.filter((r) => r.day === day);
          const on = dayRows.filter((r) => r.enabled);
          return (
            <li key={dayName} className="px-4 pb-3 pt-2.5">
              <div className="flex min-h-9 items-center justify-between gap-2">
                <div className="min-w-0">
                  <p className="text-[15px] font-bold leading-tight">{dayName}</p>
                  <p className="text-[12px] text-text-dimmed">
                    {dayRows.length === 0
                      ? 'Closed on Default'
                      : on.length === 0
                        ? `Closed for ${groupName}`
                        : `${on.length} of ${dayRows.length} ${dayRows.length === 1 ? 'slot' : 'slots'}`}
                  </p>
                </div>
                {dayRows.length > 0 && <Toggle checked={on.length > 0} onChange={(v) => setDay(day, v)} label={`${groupName} on ${dayName}`} />}
              </div>
              {dayRows.length > 0 && (
                <div className="mt-2 flex flex-col gap-1.5">
                  {dayRows.map((r) => {
                    const shortened = r.enabled && (r.start !== r.defaultStart || r.end !== r.defaultEnd);
                    return (
                      <div key={r.slotId}>
                        <div
                          className={`flex h-12 items-center gap-1 rounded-xl border pl-2 pr-2 ${
                            rowProblem(r) ? 'border-danger/60' : 'border-hud-border'
                          } ${r.enabled ? 'bg-sunken' : 'bg-transparent'}`}
                        >
                          {r.enabled ? (
                            <>
                              <TimeField bare label={`${dayName} slot from ${r.defaultStart} starts`} value={r.start} onChange={(v) => change(r.slotId, { start: v })} />
                              <span className="text-text-dimmed">–</span>
                              <TimeField bare label={`${dayName} slot from ${r.defaultStart} ends`} value={r.end} onChange={(v) => change(r.slotId, { end: v })} />
                            </>
                          ) : (
                            <span className="px-1 text-[16px] font-semibold tabular-nums text-text-dimmed line-through">
                              {r.defaultStart} – {r.defaultEnd}
                            </span>
                          )}
                          <span className="ml-auto" />
                          <Toggle checked={r.enabled} onChange={(v) => change(r.slotId, { enabled: v, start: r.defaultStart, end: r.defaultEnd })} label={`${dayName} ${r.defaultStart} – ${r.defaultEnd} for ${groupName}`} />
                        </div>
                        {shortened && (
                          <p className="mt-1 flex items-center gap-1 text-[12px] text-text-dimmed">
                            Default {r.defaultStart} – {r.defaultEnd}
                            <button
                              type="button"
                              onClick={() => change(r.slotId, { start: r.defaultStart, end: r.defaultEnd })}
                              className="ml-1 font-semibold text-brand hover:underline"
                            >
                              Use the whole slot
                            </button>
                          </p>
                        )}
                        {rowProblem(r) && <p className="mt-1 text-[12px] font-semibold text-danger">This slot {rowProblem(r)}.</p>}
                      </div>
                    );
                  })}
                </div>
              )}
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
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">Time slots saved.</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? 'Saving…' : 'Save time slots'}
        </Button>
      </div>
    </div>
  );
}
