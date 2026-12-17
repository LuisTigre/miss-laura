interface SegmentedProps<T extends string> {
  value: T;
  options: { value: T; label: string }[];
  onChange: (value: T) => void;
  label: string;
}

/** A pill switch between a few options, e.g. Day / Week / Month. */
export default function Segmented<T extends string>({ value, options, onChange, label }: SegmentedProps<T>) {
  return (
    <div role="tablist" aria-label={label} className="inline-flex rounded-xl border border-hud-border bg-sunken p-0.5">
      {options.map((option) => (
        <button
          key={option.value}
          type="button"
          role="tab"
          aria-selected={option.value === value}
          onClick={() => onChange(option.value)}
          className={`whitespace-nowrap rounded-[10px] px-3 py-1.5 text-[13px] font-semibold transition-colors ${
            option.value === value ? 'bg-brand text-on-brand' : 'text-text-dimmed hover:text-text-main'
          }`}
        >
          {option.label}
        </button>
      ))}
    </div>
  );
}
