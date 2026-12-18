import { inputClass } from './classes';

const HOURS = Array.from({ length: 24 }, (_, h) => String(h).padStart(2, '0'));
const MINUTES = ['00', '15', '30', '45'];

/** A time of day as "HH:mm", always on the 24-hour clock whatever the phone's language, in 15-minute steps. */
export default function TimeField({ value, onChange, label }: { value: string; onChange: (next: string) => void; label: string }) {
  const [hour, minute] = value ? value.split(':') : ['', ''];
  const minutes = MINUTES.includes(minute) ? MINUTES : [...MINUTES, minute].filter(Boolean).sort();
  return (
    <span className="inline-flex items-center gap-1">
      <select aria-label={`${label}, hour`} className={`${inputClass} w-auto py-2 pr-2 tabular-nums`} value={hour} onChange={(e) => onChange(`${e.target.value}:${minute || '00'}`)}>
        {HOURS.map((h) => (
          <option key={h} value={h}>
            {h}
          </option>
        ))}
      </select>
      <span className="font-bold text-text-dimmed">:</span>
      <select aria-label={`${label}, minutes`} className={`${inputClass} w-auto py-2 pr-2 tabular-nums`} value={minute} onChange={(e) => onChange(`${hour || '00'}:${e.target.value}`)}>
        {minutes.map((m) => (
          <option key={m} value={m}>
            {m}
          </option>
        ))}
      </select>
    </span>
  );
}
