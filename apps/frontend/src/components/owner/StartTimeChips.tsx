import { useState } from 'react';
import { inputClass } from '../ui/classes';
import { t as tr } from '../../i18n';

/** A sorted list of start times (HH:mm) with remove buttons and an inline "add a time" control. */
export default function StartTimeChips({ times, onChange, label }: { times: string[]; onChange: (next: string[]) => void; label: string }) {
  const [draft, setDraft] = useState('09:00');
  const add = () => {
    if (!draft || times.includes(draft)) return;
    onChange([...times, draft].sort());
  };

  return (
    <div>
      <div className="flex flex-wrap gap-2">
        {times.length === 0 && <span className="text-[13px] text-text-dimmed">{tr('o.noStartTimes')}</span>}
        {times.map((t) => (
          <span key={t} className="inline-flex h-9 items-center gap-1 rounded-full border border-hud-border bg-sunken pl-3.5 pr-1 text-[14px] font-bold">
            {t}
            <button
              type="button"
              aria-label={tr('o.removeValueLabel', { value: t, label })}
              onClick={() => onChange(times.filter((x) => x !== t))}
              className="flex h-7 w-7 items-center justify-center rounded-full text-text-dimmed hover:bg-hover hover:text-danger"
            >
              <span className="material-symbols-outlined text-[16px]">close</span>
            </button>
          </span>
        ))}
      </div>
      <div className="mt-2 flex items-center gap-2">
        <div className="w-36 shrink-0">
          <input type="time" step={900} aria-label={tr('o.newStartTimeLabel', { label })} className={`${inputClass} py-2`} value={draft} onChange={(e) => setDraft(e.target.value)} />
        </div>
        <button
          type="button"
          onClick={add}
          className="flex h-9 shrink-0 items-center gap-1 whitespace-nowrap rounded-full px-3 text-[13px] font-semibold text-brand hover:bg-hover"
          aria-label={tr('o.addStartTimeLabel', { label })}
        >
          <span className="material-symbols-outlined text-[18px]">add</span>
          {tr('o.addTime')}
        </button>
      </div>
    </div>
  );
}
