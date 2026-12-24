import { addMonths, formatDay, monthGrid, monthStart, type DayKey } from '../../lib/time';
import { t } from '../../i18n';

interface MonthCalendarProps {
  /** Any day of the month being shown. */
  month: DayKey;
  /** Days that have at least one free time. */
  freeDays: ReadonlySet<DayKey>;
  selected: DayKey | null;
  today: DayKey;
  /** Last day a client may book (today + the advance limit). */
  lastBookable: DayKey;
  loading: boolean;
  onSelect: (day: DayKey) => void;
  onMonthChange: (month: DayKey) => void;
}

/** Monday first, in the chosen language: 2024-01-01 was a Monday. */
const weekdays = () => [1, 2, 3, 4, 5, 6, 7].map((d) => formatDay(`2024-01-0${d}`, 'EEE'));

export default function MonthCalendar({ month, freeDays, selected, today, lastBookable, loading, onSelect, onMonthChange }: MonthCalendarProps) {
  const first = monthStart(month);
  const canGoBack = first > monthStart(today);
  const canGoForward = addMonths(first, 1) <= lastBookable;

  return (
    <section aria-label={t('public.calendar.chooseDay')} className="rounded-2xl border border-hud-border bg-card-bg p-3">
      <div className="mb-2 flex items-center justify-between">
        <button
          type="button"
          aria-label={t('public.calendar.previousMonth')}
          disabled={!canGoBack}
          onClick={() => onMonthChange(addMonths(first, -1))}
          className="flex h-10 w-10 items-center justify-center rounded-full text-text-main hover:bg-hover disabled:opacity-25 disabled:hover:bg-transparent"
        >
          <span className="material-symbols-outlined">chevron_left</span>
        </button>
        <h3 className="font-display text-[15px] font-bold" aria-live="polite">
          {formatDay(first, 'LLLL yyyy')}
        </h3>
        <button
          type="button"
          aria-label={t('public.calendar.nextMonth')}
          disabled={!canGoForward}
          onClick={() => onMonthChange(addMonths(first, 1))}
          className="flex h-10 w-10 items-center justify-center rounded-full text-text-main hover:bg-hover disabled:opacity-25 disabled:hover:bg-transparent"
        >
          <span className="material-symbols-outlined">chevron_right</span>
        </button>
      </div>

      <div className="grid grid-cols-7 gap-y-1 text-center">
        {weekdays().map((d) => (
          <div key={d} className="pb-1 text-[10px] font-extrabold uppercase tracking-wider text-text-dimmed">
            {d}
          </div>
        ))}
        {monthGrid(first).map((day) => {
          const inMonth = day.slice(0, 7) === first.slice(0, 7);
          if (!inMonth) return <div key={day} />;
          const free = freeDays.has(day);
          const isSelected = day === selected;
          const isToday = day === today;
          return (
            <div key={day} className="flex justify-center">
              <button
                type="button"
                disabled={!free}
                aria-pressed={isSelected}
                aria-label={t(free ? 'public.calendar.timesAvailable' : 'public.calendar.noTimes', { day: formatDay(day, 'EEEE d MMMM') })}
                onClick={() => onSelect(day)}
                className={`relative flex h-11 w-11 flex-col items-center justify-center rounded-full text-[14px] transition-colors ${
                  isSelected
                    ? 'bg-brand font-bold text-on-brand'
                    : free
                      ? 'font-semibold text-text-main hover:bg-hover'
                      : 'text-text-dimmed/50'
                } ${isToday && !isSelected ? 'ring-1 ring-hud-border' : ''} ${loading && !free ? 'animate-pulse' : ''}`}
              >
                {Number(day.slice(8))}
                {free && <span className={`absolute bottom-1.5 h-1 w-1 rounded-full ${isSelected ? 'bg-on-brand' : 'bg-brand'}`} />}
              </button>
            </div>
          );
        })}
      </div>
    </section>
  );
}
