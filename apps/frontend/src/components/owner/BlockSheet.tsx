import { useState } from 'react';
import { createTimeBlock, listCalendars } from '../../api/owner';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { dayEnd, dayKeyOf, dayStart, instantAt, minutesToTime, minutesOfDay, todayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import Segmented from '../ui/Segmented';
import { inputClass } from '../ui/classes';
import { t } from '../../i18n';

type Mode = 'day' | 'range' | 'hours';

/** "Add time off": a whole day, several days or a few hours. Blocked time cannot be booked. */
export default function BlockSheet({
  initialStart,
  initialCalendarId = null,
  level = 0,
  onClose,
  onCreated,
}: {
  initialStart?: string;
  /** The calendar the time off starts on; null means every calendar. */
  initialCalendarId?: string | null;
  level?: number;
  onClose: () => void;
  onCreated: () => void;
}) {
  const startDay = initialStart ? dayKeyOf(initialStart) : todayKey();
  const startMinutes = initialStart ? minutesOfDay(initialStart) : 9 * 60;
  const [mode, setMode] = useState<Mode>(initialStart ? 'hours' : 'day');
  const [from, setFrom] = useState(startDay);
  const [to, setTo] = useState(startDay);
  const [startTime, setStartTime] = useState(minutesToTime(startMinutes));
  const [endTime, setEndTime] = useState(minutesToTime(Math.min(startMinutes + 60, 23 * 60 + 45)));
  const [reason, setReason] = useState('');
  const [calendarId, setCalendarId] = useState<string>(initialCalendarId ?? '');
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    let startAt: string;
    let endAt: string;
    if (mode === 'day') {
      startAt = dayStart(from);
      endAt = dayEnd(from);
    } else if (mode === 'range') {
      if (to < from) return setError(t('o.theLastDayMustNot'));
      startAt = dayStart(from);
      endAt = dayEnd(to);
    } else {
      if (endTime <= startTime) return setError(t('o.theEndTimeMustBe'));
      startAt = instantAt(from, startTime);
      endAt = instantAt(from, endTime);
    }
    setBusy(true);
    setError(null);
    try {
      await createTimeBlock(startAt, endAt, reason.trim(), calendarId || null);
      onCreated();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title={t('o.addTimeOff')} subtitle={t('o.clientsCannotBookThisTime')} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Segmented
          label={t('o.kindOfTimeOff')}
          value={mode}
          onChange={setMode}
          options={[
            { value: 'day', label: t('o.oneDay') },
            { value: 'range', label: t('o.severalDays') },
            { value: 'hours', label: t('o.aFewHours') },
          ]}
        />
        <div className={mode === 'range' ? 'grid grid-cols-2 gap-3' : ''}>
          <Field label={mode === 'range' ? t('o.from') : t('o.day')}>
            <input
              type="date"
              className={inputClass}
              value={from}
              onChange={(e) => {
                setFrom(e.target.value);
                if (to < e.target.value) setTo(e.target.value);
              }}
            />
          </Field>
          {mode === 'range' && (
            <Field label={t('o.untilIncluded')}>
              <input type="date" className={inputClass} value={to} min={from} onChange={(e) => setTo(e.target.value)} />
            </Field>
          )}
        </div>
        {mode === 'hours' && (
          <div className="grid grid-cols-2 gap-3">
            <Field label={t('o.from')}>
              <input type="time" step={900} className={inputClass} value={startTime} onChange={(e) => setStartTime(e.target.value)} />
            </Field>
            <Field label={t('o.until')}>
              <input type="time" step={900} className={inputClass} value={endTime} onChange={(e) => setEndTime(e.target.value)} />
            </Field>
          </div>
        )}
        <Field label={t('o.appliesTo')} hint={t('o.timeOffBlocksOneCalendar')}>
          <select className={inputClass} value={calendarId} onChange={(e) => setCalendarId(e.target.value)}>
            <option value="">{t('o.allCalendars')}</option>
            {(calendars.data ?? [])
              .filter((c) => c.active)
              .map((c) => (
                <option key={c.id} value={c.id}>
                  {c.name}
                </option>
              ))}
          </select>
        </Field>
        <Field label={t('o.reasonOptional')}>
          <input className={inputClass} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={200} placeholder={t('o.holidayDentist')} />
        </Field>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? t('o.saving') : t('o.addTimeOff')}
        </Button>
      </div>
    </StackSheet>
  );
}
