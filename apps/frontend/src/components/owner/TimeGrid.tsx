import { useMemo, type MouseEvent } from 'react';
import type { OwnerAppointment, TimeBlock } from '../../api/types';
import { tileBackground } from '../../lib/status';
import {
  dayEnd,
  dayStart,
  formatDay,
  formatTime,
  minutesOfDay,
  todayKey,
  type DayKey,
} from '../../lib/time';
import { t } from '../../i18n';

const HOUR_PX = 56;
const GUTTER_PX = 48;

interface TimeGridProps {
  days: DayKey[];
  appointments: OwnerAppointment[];
  blocks: TimeBlock[];
  /** The tile color of an appointment (its group's color). */
  colorOf: (appointment: OwnerAppointment) => string;
  now: Date;
  /** Show the weekday header above each column (week view). */
  showDayHeaders: boolean;
  onTapEmpty: (day: DayKey, minutes: number) => void;
  onTapAppointment: (appointment: OwnerAppointment) => void;
  onTapBlock: (block: TimeBlock) => void;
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

/** Appointments that overlap in time (on different calendars, or with different staff members) sit side by side instead of on top of each other. */
function layoutLanes(items: { id: string; from: number; to: number }[]): Map<string, { lane: number; lanes: number }> {
  const sorted = [...items].sort((x, y) => x.from - y.from || x.to - y.to);
  const result = new Map<string, { lane: number; lanes: number }>();
  let cluster: { id: string; lane: number }[] = [];
  let laneEnds: number[] = [];
  let clusterEnd = -1;
  const flush = () => {
    for (const c of cluster) result.set(c.id, { lane: c.lane, lanes: laneEnds.length });
    cluster = [];
    laneEnds = [];
  };
  for (const item of sorted) {
    if (cluster.length > 0 && item.from >= clusterEnd) flush();
    let lane = laneEnds.findIndex((end) => end <= item.from);
    if (lane === -1) {
      lane = laneEnds.length;
      laneEnds.push(item.to);
    } else {
      laneEnds[lane] = item.to;
    }
    cluster.push({ id: item.id, lane });
    clusterEnd = Math.max(clusterEnd, item.to);
  }
  flush();
  return result;
}

export default function TimeGrid({ days, appointments, blocks, colorOf, now, showDayHeaders, onTapEmpty, onTapAppointment, onTapBlock, onTapDay }: TimeGridProps) {
  const today = todayKey(now);

  const { gridStart, gridEnd } = useMemo(() => {
    let min = 8 * 60;
    let max = 20 * 60;
    for (const day of days) {
      for (const a of appointments) {
        const seg = clipToDay(day, a.startAt, a.endAt);
        if (seg) {
          min = Math.min(min, seg.from);
          max = Math.max(max, seg.to);
        }
      }
    }
    return { gridStart: Math.floor(min / 60) * 60, gridEnd: Math.min(1440, Math.ceil(max / 60) * 60) };
  }, [days, appointments]);

  const height = ((gridEnd - gridStart) / 60) * HOUR_PX;
  const y = (minutes: number) => ((minutes - gridStart) / 60) * HOUR_PX;
  const hourMarks: number[] = [];
  for (let m = gridStart; m < gridEnd; m += 60) hourMarks.push(m);
  const nowMinutes = minutesOfDay(now);

  const tapColumn = (day: DayKey) => (e: MouseEvent<HTMLDivElement>) => {
    const rect = e.currentTarget.getBoundingClientRect();
    const raw = gridStart + ((e.clientY - rect.top) / HOUR_PX) * 60;
    const snapped = Math.min(gridEnd - 15, Math.max(gridStart, Math.floor(raw / 15) * 15));
    onTapEmpty(day, snapped);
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
              const lanes = layoutLanes(
                appointments.flatMap((a) => {
                  const seg = clipToDay(day, a.startAt, a.endAt);
                  return seg ? [{ id: a.id, from: seg.from, to: seg.to }] : [];
                }),
              );
              return (
                <div
                  key={day}
                  data-day={day}
                  className="relative flex-1 cursor-pointer border-l border-hud-border"
                  onClick={tapColumn(day)}
                  role="button"
                  tabIndex={-1}
                  aria-label={t('o.addSomethingOnValue', { value: formatDay(day, 'EEEE d MMMM') })}
                >
                  {blocks.map((block) => {
                    const seg = clipToDay(day, block.startAt, block.endAt);
                    if (!seg) return null;
                    return (
                      <button
                        key={block.id}
                        type="button"
                        onClick={(e) => {
                          e.stopPropagation();
                          onTapBlock(block);
                        }}
                        className="blocked-pattern absolute inset-x-0.5 overflow-hidden rounded-md border border-hud-border px-1.5 py-1 text-left text-[11px] font-semibold text-text-dimmed"
                        style={{ top: y(Math.max(seg.from, gridStart)), height: Math.max(18, y(Math.min(seg.to, gridEnd)) - y(Math.max(seg.from, gridStart))) }}
                      >
                        {block.reason || t('o.timeOff2')}
                      </button>
                    );
                  })}

                  {appointments.map((a) => {
                    const seg = clipToDay(day, a.startAt, a.endAt);
                    if (!seg) return null;
                    const color = colorOf(a);
                    const place = lanes.get(a.id) ?? { lane: 0, lanes: 1 };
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
                        className={`absolute overflow-hidden rounded-lg border-l-[3px] px-1.5 py-0.5 text-left text-text-main shadow-sm ${
                          a.status === 'CONFIRMED' ? '' : a.status === 'AWAITING_PAYMENT' ? 'border-dashed opacity-75' : 'opacity-60'
                        }`}
                        style={{
                          top,
                          height: h,
                          left: `calc(${(place.lane / place.lanes) * 100}% + 2px)`,
                          width: `calc(${100 / place.lanes}% - 4px)`,
                          backgroundColor: tileBackground(color),
                          borderLeftColor: color,
                        }}
                      >
                        <div className="truncate text-[12px] font-bold leading-tight">{a.clientName}</div>
                        {h >= 40 && (
                          <div className="truncate text-[11px] leading-tight text-text-dimmed">
                            {formatTime(a.startAt)} · {a.serviceName ?? t('o.timeOnly')}
                          </div>
                        )}
                        {a.staffName && h >= 56 && <div className="truncate text-[11px] font-semibold leading-tight text-text-dimmed">{a.staffName}</div>}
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
