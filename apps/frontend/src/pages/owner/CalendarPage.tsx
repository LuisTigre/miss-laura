import { useEffect, useMemo, useState } from 'react';
import { listAppointments, listCalendars, listGroups, listTimeBlocks } from '../../api/owner';
import type { OwnerAppointment, TimeBlock } from '../../api/types';
import AppointmentSheet from '../../components/owner/AppointmentSheet';
import BlockSheet from '../../components/owner/BlockSheet';
import MonthView from '../../components/owner/MonthView';
import NewAppointmentSheet from '../../components/owner/NewAppointmentSheet';
import TimeBlockSheet from '../../components/owner/TimeBlockSheet';
import TimeGrid from '../../components/owner/TimeGrid';
import StackSheet from '../../components/Shared/StackSheet';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Chips from '../../components/ui/Chips';
import Segmented from '../../components/ui/Segmented';
import Spinner from '../../components/ui/Spinner';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import {
  addDays,
  addMonths,
  dayStart,
  formatDay,
  instantAt,
  minutesToTime,
  monthGrid,
  monthStart,
  todayKey,
  weekStart,
  type DayKey,
} from '../../lib/time';

type View = 'day' | 'week' | 'month';

type Sheet =
  | { kind: 'appointment'; appointment: OwnerAppointment }
  | { kind: 'new'; start?: string }
  | { kind: 'block'; start?: string }
  | { kind: 'blockView'; block: TimeBlock }
  | { kind: 'choose'; day: DayKey; minutes: number };

function rangeOf(view: View, anchor: DayKey): { first: DayKey; last: DayKey; days: DayKey[] } {
  if (view === 'day') return { first: anchor, last: anchor, days: [anchor] };
  if (view === 'week') {
    const first = weekStart(anchor);
    return { first, last: addDays(first, 6), days: Array.from({ length: 7 }, (_, i) => addDays(first, i)) };
  }
  const days = monthGrid(anchor);
  return { first: days[0], last: days[days.length - 1], days };
}

function titleOf(view: View, anchor: DayKey, first: DayKey, last: DayKey): string {
  if (view === 'day') return formatDay(anchor, 'EEEE, d MMMM');
  if (view === 'week') return `${formatDay(first, 'd MMM')} – ${formatDay(last, 'd MMM')}`;
  return formatDay(anchor, 'LLLL yyyy');
}

export default function CalendarPage() {
  const [view, setView] = useState<View>(() => (window.matchMedia('(min-width: 768px)').matches ? 'week' : 'day'));
  const [anchor, setAnchor] = useState<DayKey>(todayKey());
  const [sheet, setSheet] = useState<Sheet | null>(null);
  const [calendarFilter, setCalendarFilter] = useState('all');
  const [groupFilter, setGroupFilter] = useState('all');
  const [now, setNow] = useState(() => new Date());

  useEffect(() => {
    const id = window.setInterval(() => setNow(new Date()), 60_000);
    return () => window.clearInterval(id);
  }, []);

  const { first, last, days } = useMemo(() => rangeOf(view, anchor), [view, anchor]);
  const data = useAsync(async () => {
    const from = dayStart(first);
    const to = dayStart(addDays(last, 1));
    const [appointments, blocks, groups, calendars] = await Promise.all([
      listAppointments(from, to),
      listTimeBlocks(from, to),
      listGroups(),
      listCalendars(),
    ]);
    return { appointments: appointments.filter((a) => a.status !== 'CANCELLED'), blocks, groups, calendars };
  }, `calendar:${first}:${last}`);

  useHeaderAction('New appointment', () => setSheet({ kind: 'new' }));

  const groups = useMemo(() => data.data?.groups ?? [], [data.data]);
  const calendars = (data.data?.calendars ?? []).filter((c) => c.active);
  const colorOf = useMemo(() => {
    const byGroup = new Map(groups.map((g) => [g.id, g.color]));
    return (a: OwnerAppointment) => (a.groupId ? byGroup.get(a.groupId) : undefined) ?? 'var(--brand)';
  }, [groups]);
  const visible = useMemo(() => {
    const appointments = (data.data?.appointments ?? []).filter(
      (a) => (calendarFilter === 'all' || a.calendarId === calendarFilter) && (groupFilter === 'all' || a.groupId === groupFilter),
    );
    const blocks = (data.data?.blocks ?? []).filter((b) => calendarFilter === 'all' || b.calendarId === null || b.calendarId === calendarFilter);
    return { appointments, blocks };
  }, [data.data, calendarFilter, groupFilter]);

  const step = (direction: 1 | -1) => {
    if (view === 'day') setAnchor(addDays(anchor, direction));
    else if (view === 'week') setAnchor(addDays(anchor, 7 * direction));
    else setAnchor(addMonths(monthStart(anchor), direction));
  };

  const close = () => setSheet(null);
  const changed = () => data.reload();
  const afterCreate = () => {
    close();
    data.reload();
  };

  const openDay = (day: DayKey) => {
    setAnchor(day);
    setView('day');
  };

  return (
    <div className="mx-auto w-full max-w-6xl">
      <div className="sticky top-0 z-30 border-b border-hud-border bg-main-bg/95 px-3 py-2.5 backdrop-blur-md">
        <div className="flex items-center gap-2">
          <button
            type="button"
            aria-label="Previous"
            onClick={() => step(-1)}
            className="flex h-9 w-9 items-center justify-center rounded-full text-text-main hover:bg-hover"
          >
            <span className="material-symbols-outlined">chevron_left</span>
          </button>
          <button
            type="button"
            aria-label="Next"
            onClick={() => step(1)}
            className="flex h-9 w-9 items-center justify-center rounded-full text-text-main hover:bg-hover"
          >
            <span className="material-symbols-outlined">chevron_right</span>
          </button>
          <h2 className="min-w-0 flex-1 truncate font-display text-[15px] font-bold md:text-[17px]" aria-live="polite">
            {titleOf(view, anchor, first, last)}
          </h2>
          <button
            type="button"
            onClick={() => setAnchor(todayKey())}
            className="rounded-full border border-hud-border px-3 py-1.5 text-[12px] font-bold text-text-main hover:bg-hover"
          >
            Today
          </button>
        </div>
        <div className="mt-2">
          <Segmented
            label="Calendar view"
            value={view}
            onChange={setView}
            options={[
              { value: 'day', label: 'Day' },
              { value: 'week', label: 'Week' },
              { value: 'month', label: 'Month' },
            ]}
          />
        </div>
        {calendars.length > 1 && (
          <div className="mt-2">
            <Chips
              label="Calendar"
              value={calendarFilter}
              onChange={(next) => {
                setCalendarFilter(next);
                setGroupFilter('all');
              }}
              options={[{ value: 'all', label: 'All calendars' }, ...calendars.map((c) => ({ value: c.id, label: c.name, color: c.color }))]}
            />
          </div>
        )}
        {groups.length > 1 && (
          <div className="mt-2">
            <Chips
              label="Group"
              value={groupFilter}
              onChange={setGroupFilter}
              options={[
                { value: 'all', label: 'All groups' },
                ...groups.filter((g) => calendarFilter === 'all' || g.calendarId === calendarFilter).map((g) => ({ value: g.id, label: g.name, color: g.color })),
              ]}
            />
          </div>
        )}
      </div>

      {data.error && <ErrorNotice message={data.error} onRetry={data.reload} />}
      {data.loading && !data.data && <Spinner />}

      {data.data && view !== 'month' && (
        <TimeGrid
          days={days}
          appointments={visible.appointments}
          blocks={visible.blocks}
          colorOf={colorOf}
          now={now}
          showDayHeaders={view === 'week'}
          onTapDay={openDay}
          onTapEmpty={(day, minutes) => setSheet({ kind: 'choose', day, minutes })}
          onTapAppointment={(appointment) => setSheet({ kind: 'appointment', appointment })}
          onTapBlock={(block) => setSheet({ kind: 'blockView', block })}
        />
      )}
      {data.data && view === 'month' && (
        <MonthView month={anchor} appointments={visible.appointments} blocks={visible.blocks} colorOf={colorOf} now={now} onTapDay={openDay} />
      )}

      {sheet?.kind === 'appointment' && <AppointmentSheet appointment={sheet.appointment} onClose={close} onChanged={changed} />}
      {sheet?.kind === 'new' && <NewAppointmentSheet initialStart={sheet.start} onClose={close} onCreated={afterCreate} />}
      {sheet?.kind === 'block' && <BlockSheet initialStart={sheet.start} initialCalendarId={calendarFilter === 'all' ? null : calendarFilter} onClose={close} onCreated={afterCreate} />}
      {sheet?.kind === 'blockView' && <TimeBlockSheet block={sheet.block} onClose={close} onDeleted={afterCreate} />}
      {sheet?.kind === 'choose' && (
        <StackSheet
          title={`${formatDay(sheet.day, 'EEE d MMM')}, ${minutesToTime(sheet.minutes)}`}
          subtitle="What would you like to add?"
          onClose={close}
        >
          <div className="grid gap-3 px-4 pt-4">
            <button
              type="button"
              onClick={() => setSheet({ kind: 'new', start: instantAt(sheet.day, minutesToTime(sheet.minutes)) })}
              className="flex items-center gap-3 rounded-2xl border border-hud-border bg-sunken p-4 text-left hover:border-brand"
            >
              <span className="material-symbols-outlined text-[26px] text-brand">event_available</span>
              <span>
                <span className="block text-[15px] font-bold">New appointment</span>
                <span className="block text-[12px] text-text-dimmed">Book a client at this time</span>
              </span>
            </button>
            <button
              type="button"
              onClick={() => setSheet({ kind: 'block', start: instantAt(sheet.day, minutesToTime(sheet.minutes)) })}
              className="flex items-center gap-3 rounded-2xl border border-hud-border bg-sunken p-4 text-left hover:border-brand"
            >
              <span className="material-symbols-outlined text-[26px] text-brand">event_busy</span>
              <span>
                <span className="block text-[15px] font-bold">Block time</span>
                <span className="block text-[12px] text-text-dimmed">Time off: clients cannot book it</span>
              </span>
            </button>
          </div>
        </StackSheet>
      )}
    </div>
  );
}
