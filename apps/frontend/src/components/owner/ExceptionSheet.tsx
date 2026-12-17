import { useState } from 'react';
import { createAvailabilityException } from '../../api/owner';
import type { ExceptionKind } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { todayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import Segmented from '../ui/Segmented';
import { inputClass } from '../ui/classes';

const HINTS: Record<ExceptionKind, string> = {
  DAY_OFF: 'Not working that day, whatever the weekly hours say.',
  CUSTOM_HOURS: 'Works different hours that day instead of the weekly hours. Add the day again for a second range.',
  EXTRA_SHIFT: 'Works these hours on top of the weekly hours, also on a day that is normally closed.',
};

/** Adds a date-specific change to the weekly hours: a day off, different hours or an extra shift. */
export default function ExceptionSheet({
  level = 0,
  onClose,
  onCreated,
}: {
  level?: number;
  onClose: () => void;
  onCreated: () => void;
}) {
  const [kind, setKind] = useState<ExceptionKind>('DAY_OFF');
  const [date, setDate] = useState(todayKey());
  const [startTime, setStartTime] = useState('10:00');
  const [endTime, setEndTime] = useState('14:00');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    if (kind !== 'DAY_OFF' && endTime <= startTime) return setError('The end time must be after the start time.');
    setBusy(true);
    setError(null);
    try {
      await createAvailabilityException({
        date,
        kind,
        startTime: kind === 'DAY_OFF' ? undefined : startTime,
        endTime: kind === 'DAY_OFF' ? undefined : endTime,
        reason: reason.trim() || undefined,
      });
      onCreated();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title="Change a date" subtitle="Overrides the weekly hours for one day" onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Segmented
          label="Kind of change"
          value={kind}
          onChange={setKind}
          options={[
            { value: 'DAY_OFF', label: 'Day off' },
            { value: 'CUSTOM_HOURS', label: 'Other hours' },
            { value: 'EXTRA_SHIFT', label: 'Extra shift' },
          ]}
        />
        <p className="text-[13px] text-text-dimmed">{HINTS[kind]}</p>
        <Field label="Day">
          <input type="date" className={inputClass} value={date} onChange={(e) => setDate(e.target.value)} />
        </Field>
        {kind !== 'DAY_OFF' && (
          <div className="grid grid-cols-2 gap-3">
            <Field label="From">
              <input type="time" step={900} className={inputClass} value={startTime} onChange={(e) => setStartTime(e.target.value)} />
            </Field>
            <Field label="Until">
              <input type="time" step={900} className={inputClass} value={endTime} onChange={(e) => setEndTime(e.target.value)} />
            </Field>
          </div>
        )}
        <Field label="Reason (optional)">
          <input className={inputClass} value={reason} onChange={(e) => setReason(e.target.value)} maxLength={200} placeholder="Holiday, training, ..." />
        </Field>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy || !date} onClick={save}>
          {busy ? 'Saving…' : 'Save change'}
        </Button>
      </div>
    </StackSheet>
  );
}
