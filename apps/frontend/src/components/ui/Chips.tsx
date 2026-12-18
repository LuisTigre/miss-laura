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
  small = false,
}: {
  value: T;
  options: Chip<T>[];
  onChange: (value: T) => void;
  label: string;
  /** Smaller, quieter chips, for a filter. */
  small?: boolean;
}) {
  return (
    <div role="tablist" aria-label={label} className={`no-scrollbar -mx-4 flex overflow-x-auto px-4 pb-1 ${small ? 'gap-1.5' : 'gap-2'}`}>
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="tab"
          aria-selected={option.value === value}
          onClick={() => onChange(option.value)}
          className={`inline-flex shrink-0 items-center rounded-full border font-semibold transition-colors ${
            small ? 'h-7 gap-1.5 px-2.5 text-[12px]' : 'h-9 gap-2 px-3.5 text-[13px]'
          } ${
            option.value === value ? 'border-brand bg-brand/12 text-text-main' : 'border-hud-border text-text-dimmed hover:text-text-main'
          }`}
        >
          {option.color && <span className={`${small ? 'h-2 w-2' : 'h-2.5 w-2.5'} shrink-0 rounded-full`} style={{ backgroundColor: option.color }} aria-hidden />}
          {option.label}
        </button>
      ))}
    </div>
  );
}
