import { getOwnerAvailability } from '../../api/owner';
import { useAsync } from '../../hooks/useAsync';
import { formatTime, todayKey, type DayKey } from '../../lib/time';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';

interface SlotPickerProps {
  durationMinutes: number;
  day: DayKey;
  onDayChange: (day: DayKey) => void;
  /** Selected start, ISO instant. */
  value: string | null;
  onChange: (startAt: string) => void;
  /** When moving an appointment, its own time must stay pickable. */
  excludeAppointmentId?: string;
}

/** Pick a day, then one of its free start times. The owner's list ignores the minimum-notice rule. */
export default function SlotPicker({ durationMinutes, day, onDayChange, value, onChange, excludeAppointmentId }: SlotPickerProps) {
  const availability = useAsync(
    () => getOwnerAvailability(durationMinutes, day, day, excludeAppointmentId),
    `slots:${durationMinutes}:${day}:${excludeAppointmentId ?? ''}`,
  );
  const times = availability.data?.days[day] ?? [];

  return (
    <div className="space-y-3">
      <Field label="Day">
        <input
          type="date"
          className={inputClass}
          value={day}
          min={todayKey()}
          onChange={(e) => e.target.value && onDayChange(e.target.value)}
        />
      </Field>
      {availability.loading && !availability.data && <Spinner />}
      {availability.error && <ErrorNotice message={availability.error} onRetry={availability.reload} />}
      {availability.data && times.length === 0 && (
        <p className="rounded-xl bg-hover px-4 py-3 text-center text-[14px] text-text-dimmed">No free times on this day.</p>
      )}
      <div className="grid grid-cols-4 gap-2">
        {times.map((iso) => (
          <button
            key={iso}
            type="button"
            onClick={() => onChange(iso)}
            aria-pressed={iso === value}
            className={`h-10 rounded-xl border text-[14px] font-bold transition-colors ${
              iso === value ? 'border-brand bg-brand text-on-brand' : 'border-hud-border bg-sunken hover:border-brand'
            }`}
          >
            {formatTime(iso)}
          </button>
        ))}
      </div>
    </div>
  );
}
