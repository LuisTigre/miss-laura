import { inputClass } from './classes';

/**
 * A time of day as "HH:mm", picked with the phone's own time picker (the clock dial on Android, the wheels on iPhone)
 * in one tap. The picker shows 12 or 24 hours as the phone is set; the value is always stored on the 24-hour clock.
 */
export default function TimeField({ value, onChange, label }: { value: string; onChange: (next: string) => void; label: string }) {
  return (
    <input
      type="time"
      aria-label={label}
      className={`${inputClass} w-[8.5rem] py-2 tabular-nums`}
      value={value}
      onChange={(e) => e.target.value && onChange(e.target.value)}
    />
  );
}
