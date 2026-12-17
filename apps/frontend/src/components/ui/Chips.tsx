export interface Chip<T extends string> {
  value: T;
  label: string;
  /** A color dot in front of the label (a group or calendar color). */
  color?: string;
}

/** A row of selectable chips that scrolls sideways on a phone. */
export default function Chips<T extends string>({
  value,
  options,
  onChange,
  label,
}: {
  value: T;
  options: Chip<T>[];
  onChange: (value: T) => void;
  label: string;
}) {
  return (
    <div role="tablist" aria-label={label} className="no-scrollbar -mx-4 flex gap-2 overflow-x-auto px-4 pb-1">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="tab"
          aria-selected={option.value === value}
          onClick={() => onChange(option.value)}
          className={`inline-flex h-9 shrink-0 items-center gap-2 rounded-full border px-3.5 text-[13px] font-semibold transition-colors ${
            option.value === value ? 'border-brand bg-brand/12 text-text-main' : 'border-hud-border text-text-dimmed hover:text-text-main'
          }`}
        >
          {option.color && <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: option.color }} aria-hidden />}
          {option.label}
        </button>
      ))}
    </div>
  );
}
