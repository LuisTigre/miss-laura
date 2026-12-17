import { useMemo, type MouseEvent } from 'react';
import type { HoursRange, OwnerAppointment, OwnerService, TimeBlock } from '../../api/types';
import { tileBackground } from '../../lib/status';
import {
  dayEnd,
  dayStart,
  formatDay,
  formatTime,
  isoWeekday,
  minutesOfDay,
  timeToMinutes,
  todayKey,
  type DayKey,
} from '../../lib/time';

const HOUR_PX = 56;
const GUTTER_PX = 48;

interface TimeGridProps {
  days: DayKey[];
  appointments: OwnerAppointment[];
  blocks: TimeBlock[];
  hours: HoursRange[];
  services: OwnerService[];
  now: Date;
  /** Show the weekday header above each column (week view). */
  showDayHeaders: boolean;
  onTapEmpty: (day: DayKey, minutes: number) => void;
  onTapAppointment: (appointment: OwnerAppointment) => void;
  /** A tap on a blocked (unavailable) slot, with the day and the snapped time of the tap. */
  onTapBlock: (block: TimeBlock, day: DayKey, minutes: number) => void;
  onTapDay: (day: DayKey) => void;
}

interface Segment {
  from: number;
  to: number;
}

/** The part of [start, end) that falls on `day`, as minutes since midnight. Null when it misses the day. */
function clipToDay(day: DayKey, startAt: string, endAt: string): Segment | null {
  const dayFrom = new Date(dayStart(day)).getTime();
  const dayTo = new Date(dayEnd(day)).getTime();
  const s = new Date(startAt).getTime();
  const e = new Date(endAt).getTime();
  if (e <= dayFrom || s >= dayTo) return null;
  return { from: s <= dayFrom ? 0 : minutesOfDay(startAt), to: e >= dayTo ? 1440 : minutesOfDay(endAt) };
}

function rangesFor(hours: HoursRange[], day: DayKey): Segment[] {
  const weekday = isoWeekday(day);
  return hours
    .filter((h) => h.dayOfWeek === weekday)
    .map((h) => ({ from: timeToMinutes(h.startTime), to: timeToMinutes(h.endTime) }))
    .sort((a, b) => a.from - b.from);
}

/** Everything in [from, to) that the open ranges do not cover. */
function closedSegments(open: Segment[], from: number, to: number): Segment[] {
  const closed: Segment[] = [];
  let cursor = from;
  for (const range of open) {
    if (range.from > cursor) closed.push({ from: cursor, to: Math.min(range.from, to) });
    cursor = Math.max(cursor, range.to);
  }
  if (cursor < to) closed.push({ from: cursor, to });
  return closed.filter((s) => s.to > s.from);
}

export default function TimeGrid({ days, appointments, blocks, hours, services, now, showDayHeaders, onTapEmpty, onTapAppointment, onTapBlock, onTapDay }: TimeGridProps) {
  const colorOf = useMemo(() => new Map(services.map((s) => [s.id, s.color])), [services]);
  const today = todayKey(now);

  const { gridStart, gridEnd } = useMemo(() => {
    let min = 8 * 60;
    let max = 20 * 60;
    for (const day of days) {
      for (const r of rangesFor(hours, day)) {
        min = Math.min(min, r.from);
        max = Math.max(max, r.to);
      }
      for (const a of appointments) {
        const seg = clipToDay(day, a.startAt, a.endAt);
        if (seg) {
          min = Math.min(min, seg.from);
          max = Math.max(max, seg.to);
        }
      }
    }
    return { gridStart: Math.floor(min / 60) * 60, gridEnd: Math.min(1440, Math.ceil(max / 60) * 60) };
  }, [days, hours, appointments]);

  const height = ((gridEnd - gridStart) / 60) * HOUR_PX;
  const y = (minutes: number) => ((minutes - gridStart) / 60) * HOUR_PX;
  const hourMarks: number[] = [];
  for (let m = gridStart; m < gridEnd; m += 60) hourMarks.push(m);
  const nowMinutes = minutesOfDay(now);

  const minutesAt = (e: MouseEvent<HTMLElement>, column: HTMLElement) => {
    const rect = column.getBoundingClientRect();
    const raw = gridStart + ((e.clientY - rect.top) / HOUR_PX) * 60;
    return Math.min(gridEnd - 15, Math.max(gridStart, Math.floor(raw / 15) * 15));
  };

  const tapColumn = (day: DayKey) => (e: MouseEvent<HTMLDivElement>) => {
    onTapEmpty(day, minutesAt(e, e.currentTarget));
  };

  const wide = days.length > 1;

  return (
    <div className="overflow-x-auto">
      <div style={{ minWidth: wide ? 640 : undefined }}>
        {showDayHeaders && (
          <div className="flex border-b border-hud-border bg-main-bg/95 backdrop-blur-md" style={{ paddingLeft: GUTTER_PX }}>
            {days.map((day) => (
              <button
                key={day}
                type="button"
                onClick={() => onTapDay(day)}
                className="flex-1 border-l border-hud-border py-1.5 text-center hover:bg-hover"
              >
                <div className="text-[10px] font-extrabold uppercase tracking-wider text-text-dimmed">{formatDay(day, 'EEE')}</div>
                <div
                  className={`mx-auto mt-0.5 flex h-7 w-7 items-center justify-center rounded-full text-[14px] font-bold ${
                    day === today ? 'bg-brand text-on-brand' : ''
                  }`}
                >
                  {Number(day.slice(8))}
                </div>
              </button>
            ))}
          </div>
        )}

        <div className="relative flex" style={{ height }}>
          <div className="relative shrink-0" style={{ width: GUTTER_PX }}>
            {hourMarks.map((m) => (
              <div key={m} className="absolute right-2 -translate-y-1/2 text-[11px] font-semibold text-text-dimmed" style={{ top: y(m) + (m === gridStart ? 8 : 0) }}>
                {String(m / 60).padStart(2, '0')}:00
              </div>
            ))}
          </div>

          <div className="relative flex flex-1">
            {hourMarks.map((m) => (
              <div key={m} className="pointer-events-none absolute inset-x-0 border-t border-hud-border" style={{ top: y(m) }} />
            ))}

            {days.map((day) => {
              const open = rangesFor(hours, day);
              return (
                <div
                  key={day}
                  data-day={day}
                  className="relative flex-1 cursor-pointer border-l border-hud-border"
                  onClick={tapColumn(day)}
                  role="button"
                  tabIndex={-1}
                  aria-label={`Add something on ${formatDay(day, 'EEEE d MMMM')}`}
                >
                  {closedSegments(open, gridStart, gridEnd).map((s) => (
                    <div key={s.from} className="pointer-events-none absolute inset-x-0 bg-[var(--closed-bg)]" style={{ top: y(s.from), height: y(s.to) - y(s.from) }} />
                  ))}

                  {blocks.map((block) => {
                    const seg = clipToDay(day, block.startAt, block.endAt);
                    if (!seg) return null;
                    return (
                      <button
                        key={block.id}
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          const column = e.currentTarget.parentElement;
                          onTapBlock(block, day, column ? minutesAt(e, column) : Math.max(seg.from, gridStart));
                        }}
                        className="blocked-pattern absolute inset-x-0.5 overflow-hidden rounded-md border border-hud-border px-1.5 py-1 text-left text-[11px] font-semibold text-text-dimmed"
                        style={{ top: y(Math.max(seg.from, gridStart)), height: Math.max(18, y(Math.min(seg.to, gridEnd)) - y(Math.max(seg.from, gridStart))) }}
                      >
                        {block.reason || 'Time off'}
                      </button>
                    );
                  })}

                  {appointments.map((a) => {
                    const seg = clipToDay(day, a.startAt, a.endAt);
                    if (!seg) return null;
                    const color = colorOf.get(a.serviceId) ?? 'var(--brand)';
                    const top = y(seg.from);
                    const h = Math.max(22, y(seg.to) - top - 1);
                    return (
                      <button
                        key={a.id}
                        type="button"
                        data-appointment={a.id}
                        onClick={(e) => {
                          e.stopPropagation();
                          onTapAppointment(a);
                        }}
                        className={`absolute inset-x-0.5 overflow-hidden rounded-lg border-l-[3px] px-1.5 py-0.5 text-left text-text-main shadow-sm ${
                          a.status === 'CONFIRMED' ? '' : a.status === 'AWAITING_PAYMENT' ? 'border-dashed opacity-75' : 'opacity-60'
                        }`}
                        style={{ top, height: h, backgroundColor: tileBackground(color), borderLeftColor: color }}
                      >
                        <div className="truncate text-[12px] font-bold leading-tight">{a.clientName}</div>
                        {h >= 40 && (
                          <div className="truncate text-[11px] leading-tight text-text-dimmed">
                            {formatTime(a.startAt)} · {a.serviceName}
                          </div>
                        )}
                      </button>
                    );
                  })}

                  {day === today && nowMinutes >= gridStart && nowMinutes <= gridEnd && (
                    <div className="pointer-events-none absolute inset-x-0 z-10" style={{ top: y(nowMinutes) }}>
                      <div className="relative h-0.5 bg-[var(--now-line)]">
                        <span className="absolute -left-1 -top-[3px] h-2 w-2 rounded-full bg-[var(--now-line)]" />
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      </div>
    </div>
  );
}
