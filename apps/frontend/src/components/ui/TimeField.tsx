import { inputClass } from "./classes";

/**
 * A time of day as "HH:mm", picked with the phone's own time picker (the clock dial on Android, the wheels on iPhone)
 * in one tap. The picker shows 12 or 24 hours as the phone is set; the value is always stored on the 24-hour clock.
 */
export default function TimeField({
  value,
  onChange,
  label,
  className = "w-[8.5rem]",
}: {
  value: string;
  onChange: (next: string) => void;
  label: string;
  /** The field's width classes. */
  className?: string;
}) {
  return (
    <input
      type="time"
      aria-label={label}
      className={`${inputClass.replace("w-full", "")} ${className} px-2.5 py-2 tabular-nums`}
      value={value}
      onChange={(e) => e.target.value && onChange(e.target.value)}
    />
  );
}
