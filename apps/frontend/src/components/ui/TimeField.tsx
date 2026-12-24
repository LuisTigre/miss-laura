import { inputClass } from './classes';

/**
 * A time of day as "HH:mm", picked with the phone's own time picker (the clock dial on Android, the wheels on iPhone)
 * in one tap. The picker shows 12 or 24 hours as the phone is set; the value is always stored on the 24-hour clock.
 * `bare` drops the box and the clock icon, for a time shown as text inside a row of its own.
 */
export default function TimeField({
  value,
  onChange,
  label,
  bare = false,
}: {
  value: string;
  onChange: (next: string) => void;
  label: string;
  bare?: boolean;
}) {
  const look = bare
    ? 'time-bare w-[5.5rem] cursor-pointer rounded-lg bg-transparent px-1 py-1 text-[16px] font-semibold text-text-main hover:bg-hover focus:bg-hover focus:outline-none'
    : `${inputClass} w-[8.5rem] py-2`;
  return (
    <input
      type="time"
      aria-label={label}
      className={`${look} tabular-nums`}
      value={value}
      onClick={(e) => {
        try {
          e.currentTarget.showPicker?.();
        } catch {
          // Browsers that refuse showPicker() still open their picker on their own.
        }
      }}
      onChange={(e) => e.target.value && onChange(e.target.value)}
    />
  );
}
