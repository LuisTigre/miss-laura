import { useEffect, useState } from 'react';
import { getSlotRules, saveSlotRules } from '../../api/owner';
import type { DefaultSlot } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES } from '../../lib/weekdays';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import Toggle from '../ui/Toggle';
import { t } from '../../i18n';

interface Row {
  slotId: string;
  day: number;
  start: string;
  end: string;
  enabled: boolean;
}

function toRows(slots: DefaultSlot[]): Row[] {
  return slots.map((s) => ({ slotId: s.slotId, day: s.dayOfWeek - 1, start: s.startTime.slice(0, 5), end: s.endTime.slice(0, 5), enabled: s.enabled }));
}

/**
 * The time slots of a group other than Default: the Default slots, each of which (or a whole day) the group can turn
 * off. When the Default slots change, the group follows.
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
      // Load the server's choices into the editor once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setRows(r);
      setSaved(JSON.stringify(r));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!rows) return <Spinner />;

  const set = (pick: (r: Row) => boolean, enabled: boolean) => {
    setRows(rows.map((r) => (pick(r) ? { ...r, enabled } : r)));
    setJustSaved(false);
    setError(null);
  };
  const dirty = JSON.stringify(rows) !== saved;

  const save = async () => {
    setBusy(true);
    setError(null);
    try {
      const result = toRows(await saveSlotRules(groupId, rows.map((r) => ({ slotId: r.slotId, enabled: r.enabled }))));
      setRows(result);
      setSaved(JSON.stringify(result));
      setJustSaved(true);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (rows.length === 0) {
    return (
      <p className="px-4 py-3 text-[13px] text-text-dimmed">
        {t('o.defaultHasNoTimeSlots')}{' '}{groupName}{' '}{t('o.followsThem')}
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
                      ? t('o.closedOnDefault')
                      : on.length === 0
                        ? t('o.closedForGroupname', { groupName })
                        : t('count.slotsOf', { on: on.length, count: dayRows.length })}
                  </p>
                </div>
                {dayRows.length > 0 && (
                  <Toggle checked={on.length > 0} onChange={(v) => set((r) => r.day === day, v)} label={`${groupName} on ${dayName}`} />
                )}
              </div>
              {dayRows.length > 1 && (
                <div className="mt-2 flex flex-col gap-1.5">
                  {dayRows.map((r) => (
                    <div
                      key={r.slotId}
                      className={`flex h-12 items-center rounded-xl border border-hud-border pl-3 pr-2 ${r.enabled ? 'bg-sunken' : 'bg-transparent'}`}
                    >
                      <span className={`text-[16px] font-semibold tabular-nums ${r.enabled ? '' : 'text-text-dimmed line-through'}`}>
                        {r.start} – {r.end}
                      </span>
                      <span className="ml-auto" />
                      <Toggle checked={r.enabled} onChange={(v) => set((x) => x.slotId === r.slotId, v)} label={`${dayName} ${r.start} – ${r.end} for ${groupName}`} />
                    </div>
                  ))}
                </div>
              )}
              {dayRows.length === 1 && (
                <p className={`mt-1 text-[14px] font-semibold tabular-nums ${dayRows[0].enabled ? '' : 'text-text-dimmed line-through'}`}>
                  {dayRows[0].start} – {dayRows[0].end}
                </p>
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
        {justSaved && !dirty && <p className="text-center text-[13px] font-semibold text-success">{t('o.timeSlotsSaved')}</p>}
        <Button block disabled={!dirty || busy} onClick={save}>
          {busy ? t('o.saving') : t('o.saveTimeSlots')}
        </Button>
      </div>
    </div>
  );
}
