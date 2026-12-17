export default function Toggle({ checked, onChange, label }: { checked: boolean; onChange: (checked: boolean) => void; label: string }) {
  return (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={label}
      onClick={() => onChange(!checked)}
      className={`relative h-6 w-11 shrink-0 rounded-full border transition-colors ${checked ? 'border-brand bg-brand' : 'border-hud-border bg-sunken'}`}
    >
      <span
        className={`absolute top-0.5 rounded-full transition-all ${checked ? 'left-[22px] bg-on-brand' : 'left-0.5 bg-text-dimmed'}`}
        style={{ width: 18, height: 18 }}
      />
    </button>
  );
}
