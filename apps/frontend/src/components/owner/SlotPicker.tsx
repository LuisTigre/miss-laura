import type { AsyncState } from '../../hooks/useAsync';
import { formatTime, instantAt, sameInstant, todayKey, type DayKey } from '../../lib/time';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';
import { t } from '../../i18n';

interface SlotPickerProps {
  /** Free times for `day`, from useSlots. The parent owns them so it can tell whether its chosen time is still offered. */
  slots: AsyncState<string[]>;
  day: DayKey;
  onDayChange: (day: DayKey) => void;
  /** Selected start, ISO instant. */
  value: string | null;
  onChange: (startAt: string) => void;
  /** Also offer a free time field: the owner can book any time, not only the offered ones. */
  allowCustom?: boolean;
}

/** Pick a day, then one of its free start times. The owner's list ignores the minimum-notice rule. */
export default function SlotPicker({ slots: availability, day, onDayChange, value, onChange, allowCustom = false }: SlotPickerProps) {
  const times = availability.data ?? [];

  return (
    <div className="space-y-3">
      <Field label={t('o.day')}>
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
        <p className="rounded-xl bg-hover px-4 py-3 text-center text-[14px] text-text-dimmed">{t('o.noFreeTimesOnThis')}</p>
      )}
      <div className="grid grid-cols-4 gap-2">
        {times.map((iso) => (
          <button
            key={iso}
            type="button"
            onClick={() => onChange(iso)}
            aria-pressed={value !== null && sameInstant(iso, value)}
            className={`h-10 rounded-xl border text-[14px] font-bold transition-colors ${
              value !== null && sameInstant(iso, value) ? 'border-brand bg-brand text-on-brand' : 'border-hud-border bg-sunken hover:border-brand'
            }`}
          >
            {formatTime(iso)}
          </button>
        ))}
      </div>
      {allowCustom && (
        <Field label={t('o.orAnyOtherTime')} hint={t('o.bookedEvenOutsideTheUsual')}>
          <input
            type="time"
            step={300}
            className={inputClass}
            value={value ? formatTime(value) : ''}
            onChange={(e) => e.target.value && onChange(instantAt(day, e.target.value))}
          />
        </Field>
      )}
    </div>
  );
}
