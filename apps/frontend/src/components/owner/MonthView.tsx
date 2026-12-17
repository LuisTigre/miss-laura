import type { OwnerAppointment, OwnerService, TimeBlock } from '../../api/types';
import { dayEnd, dayKeyOf, dayStart, formatDay, monthGrid, todayKey, type DayKey } from '../../lib/time';

const WEEKDAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** A month at a glance: tap a day to open it. */
export default function MonthView({
  month,
  appointments,
  blocks,
  services,
  now,
  onTapDay,
}: {
  month: DayKey;
  appointments: OwnerAppointment[];
  blocks: TimeBlock[];
  services: OwnerService[];
  now: Date;
  onTapDay: (day: DayKey) => void;
}) {
  const today = todayKey(now);
  const colorOf = new Map(services.map((s) => [s.id, s.color]));
  const byDay = new Map<DayKey, OwnerAppointment[]>();
  for (const a of appointments) {
    const key = dayKeyOf(a.startAt);
    byDay.set(key, [...(byDay.get(key) ?? []), a]);
  }
  const blockedWholeDay = (day: DayKey) =>
    blocks.some((b) => new Date(b.startAt).getTime() <= new Date(dayStart(day)).getTime() && new Date(b.endAt).getTime() >= new Date(dayEnd(day)).getTime());

  return (
    <div className="px-2 pb-4 pt-2">
      <div className="grid grid-cols-7">
        {WEEKDAYS.map((d) => (
          <div key={d} className="pb-1.5 text-center text-[10px] font-extrabold uppercase tracking-wider text-text-dimmed">
            {d}
          </div>
        ))}
        {monthGrid(month).map((day) => {
          const inMonth = day.slice(0, 7) === month.slice(0, 7);
          const list = byDay.get(day) ?? [];
          const blocked = blockedWholeDay(day);
          return (
            <button
              key={day}
              type="button"
              data-day={day}
              onClick={() => onTapDay(day)}
              aria-label={`${formatDay(day, 'EEEE d MMMM')}, ${list.length} appointments${blocked ? ', time off' : ''}`}
              className={`flex min-h-[64px] flex-col items-center gap-1 border border-hud-border px-0.5 py-1.5 transition-colors hover:bg-hover md:min-h-[96px] ${
                blocked ? 'blocked-pattern' : ''
              } ${inMonth ? '' : 'opacity-40'}`}
            >
              <span
                className={`flex h-6 w-6 items-center justify-center rounded-full text-[13px] font-semibold ${
                  day === today ? 'bg-brand text-on-brand' : ''
                }`}
              >
                {Number(day.slice(8))}
              </span>
              {list.length > 0 && (
                <span className="flex flex-wrap items-center justify-center gap-0.5 px-1">
                  {list.slice(0, 4).map((a) => (
                    <span key={a.id} className="h-1.5 w-1.5 rounded-full" style={{ backgroundColor: colorOf.get(a.serviceId) ?? 'var(--brand)' }} />
                  ))}
                  {list.length > 4 && <span className="text-[10px] font-bold text-text-dimmed">+{list.length - 4}</span>}
                </span>
              )}
              {list.length > 0 && <span className="hidden text-[11px] font-semibold text-text-dimmed md:block">{list.length} booked</span>}
            </button>
          );
        })}
      </div>
    </div>
  );
}
