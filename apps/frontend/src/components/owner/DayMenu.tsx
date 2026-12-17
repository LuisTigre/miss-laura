import { useEffect, useRef, useState } from 'react';

/** The "..." menu on a weekday row of a weekly editor. */
export default function DayMenu({ day, disabled, onCopyToWeek }: { day: string; disabled: boolean; onCopyToWeek: () => void }) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);

  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent | KeyboardEvent) => {
      if (e instanceof KeyboardEvent ? e.key === 'Escape' : !ref.current?.contains(e.target as Node)) setOpen(false);
    };
    document.addEventListener('mousedown', close);
    document.addEventListener('keydown', close);
    return () => {
      document.removeEventListener('mousedown', close);
      document.removeEventListener('keydown', close);
    };
  }, [open]);

  return (
    <div ref={ref} className="relative">
      <button
        type="button"
        onClick={() => setOpen(!open)}
        className="flex h-9 w-9 items-center justify-center rounded-full text-text-dimmed hover:bg-hover"
        aria-label={`More options for ${day}`}
        aria-haspopup="menu"
        aria-expanded={open}
        title="More options"
      >
        <span className="material-symbols-outlined text-[20px]">more_horiz</span>
      </button>
      {open && (
        <div role="menu" className="absolute right-0 top-full z-10 mt-1 min-w-[10rem] rounded-xl border border-hud-border bg-card-bg py-1 shadow-lg">
          <button
            type="button"
            role="menuitem"
            disabled={disabled}
            onClick={() => {
              setOpen(false);
              onCopyToWeek();
            }}
            className="flex w-full items-center gap-2 px-3 py-2 text-left text-[14px] font-semibold hover:bg-hover disabled:opacity-50"
          >
            <span className="material-symbols-outlined text-[18px]">content_copy</span>
            To all week
          </button>
        </div>
      )}
    </div>
  );
}
