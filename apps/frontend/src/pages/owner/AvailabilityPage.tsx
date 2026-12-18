import { useState } from 'react';
import { listCalendars, listGroups, listSlotOverrides, listTimeBlocks } from '../../api/owner';
import type { SlotOverride, TimeBlock } from '../../api/types';
import BlockSheet from '../../components/owner/BlockSheet';
import OverrideSheet from '../../components/owner/OverrideSheet';
import TimeBlockSheet from '../../components/owner/TimeBlockSheet';
import GroupSlotRules from '../../components/owner/GroupSlotRules';
import WeeklySlots from '../../components/owner/WeeklySlots';
import Button from '../../components/ui/Button';
import { inputClass } from '../../components/ui/classes';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import SectionLabel from '../../components/ui/SectionLabel';
import Spinner from '../../components/ui/Spinner';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { describeBlock } from '../../lib/blocks';
import { addDays, dayStart, formatDay, todayKey } from '../../lib/time';

export default function AvailabilityPage() {
  const groups = useAsync(listGroups, 'owner-groups');
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const blocks = useAsync(() => listTimeBlocks(dayStart(todayKey()), dayStart(addDays(todayKey(), 731))), 'time-blocks');
  const [pickedGroup, setPickedGroup] = useState<string | null>(null);
  const [adding, setAdding] = useState(false);
  const [selected, setSelected] = useState<TimeBlock | null>(null);
  const [override, setOverride] = useState<SlotOverride | 'new' | null>(null);

  useHeaderAction('Add time off', () => setAdding(true));

  // Default first: every other group follows its time slots.
  const groupList = [...(groups.data ?? [])].sort((a, b) => Number(b.defaultGroup) - Number(a.defaultGroup));
  const group = groupList.find((g) => g.id === pickedGroup) ?? groupList[0];
  const calendar = calendars.data?.find((c) => c.id === group?.calendarId);
  const overrides = useAsync(
    () => (group ? listSlotOverrides(todayKey(), addDays(todayKey(), 731), group.id) : Promise.resolve([])),
    `slot-overrides:${group?.id ?? ''}`,
  );
  const calendarName = (id: string | null) => (id === null ? 'All calendars' : (calendars.data?.find((c) => c.id === id)?.name ?? ''));

  return (
    <div className="mx-auto w-full max-w-3xl pb-6">
      <div className="px-4 pt-4">
        <SectionLabel>Group</SectionLabel>
        <p className="mb-2 mt-1 text-[13px] text-text-dimmed">
          Set your hours on Default. Every other group follows them, and can only turn slots off or make them shorter.
        </p>
        {groups.error && <ErrorNotice message={groups.error} onRetry={groups.reload} />}
        {groups.loading && !groups.data && <Spinner />}
        {group && (
          <div className="relative">
            <span className="pointer-events-none absolute left-3.5 top-1/2 h-3 w-3 -translate-y-1/2 rounded-full" style={{ background: group.color }} aria-hidden />
            <select
              aria-label="Group"
              className={`${inputClass} appearance-none pl-9 pr-10 font-semibold`}
              value={group.id}
              onChange={(e) => setPickedGroup(e.target.value)}
            >
              {groupList.map((g) => (
                <option key={g.id} value={g.id}>
                  {g.name}
                  {g.defaultGroup ? ' (your hours)' : ''}
                  {!g.active ? ' (inactive)' : ''}
                </option>
              ))}
            </select>
            <span className="material-symbols-outlined pointer-events-none absolute right-3 top-1/2 -translate-y-1/2 text-text-dimmed">expand_more</span>
          </div>
        )}
        {groups.data && groupList.length === 0 && (
          <EmptyState icon="diversity_3" title="No groups yet">
            Create a group on the Groups screen, then set its times here.
          </EmptyState>
        )}
      </div>

      {group && (
        <>
          <div className="px-4 pb-2 pt-6">
            <SectionLabel>Time slots</SectionLabel>
            <p className="mt-1 text-[13px] text-text-dimmed">
              {group.defaultGroup
                ? 'Your hours. A client picks a slot, and her booking holds the whole slot. Every group follows these slots.'
                : `${group.name} follows your Default slots. Turn off what ${group.name} cannot book, or make a slot shorter.`}
            </p>
          </div>
          {group.defaultGroup ? (
            <WeeklySlots key={`slots-${group.id}`} groupId={group.id} />
          ) : (
            <GroupSlotRules key={`rules-${group.id}`} groupId={group.id} groupName={group.name} />
          )}


          <div className="flex items-center justify-between px-4 pb-2 pt-6">
            <SectionLabel>Changes for a date</SectionLabel>
            <Button small variant="soft" onClick={() => setOverride('new')}>
              <span className="material-symbols-outlined text-[18px]">add</span>
              Change a date
            </Button>
          </div>
          {overrides.error && <ErrorNotice message={overrides.error} onRetry={overrides.reload} />}
          {overrides.data && overrides.data.length === 0 && (
            <p className="px-4 pb-2 text-[13px] text-text-dimmed">No date changes. Use one to close a day or offer other start times on it.</p>
          )}
          <ul className="border-t border-hud-border">
            {(overrides.data ?? []).map((o) => (
              <li key={o.id}>
                <button type="button" onClick={() => setOverride(o)} className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3 text-left hover:bg-hover">
                  <span className="min-w-0 flex-1">
                    <span className="block text-[14px] font-semibold">{formatDay(o.date, 'EEE d MMM yyyy')}</span>
                    <span className="block truncate text-[12px] text-text-dimmed">
                      {o.closed ? 'Closed' : o.startTimes.map((t) => t.slice(0, 5)).join(', ')}
                      {o.groupId === null && ' · all groups'}
                    </span>
                  </span>
                  <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
                </button>
              </li>
            ))}
          </ul>
        </>
      )}

      <div className="flex items-center justify-between px-4 pb-2 pt-6">
        <SectionLabel>Time off</SectionLabel>
        <Button small variant="soft" onClick={() => setAdding(true)}>
          <span className="material-symbols-outlined text-[18px]">add</span>
          Add time off
        </Button>
      </div>
      {blocks.error && <ErrorNotice message={blocks.error} onRetry={blocks.reload} />}
      {blocks.loading && !blocks.data && <Spinner />}
      {blocks.data && blocks.data.length === 0 && (
        <EmptyState icon="beach_access" title="No time off planned">
          Holidays and appointments elsewhere go here. Nobody can book those times on the calendar you choose.
        </EmptyState>
      )}
      <ul className="border-t border-hud-border">
        {[...(blocks.data ?? [])]
          .sort((a, b) => a.startAt.localeCompare(b.startAt))
          .map((block) => (
            <li key={block.id}>
              <button
                type="button"
                onClick={() => setSelected(block)}
                className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3 text-left hover:bg-hover"
              >
                <span className="blocked-pattern h-9 w-1.5 shrink-0 rounded-full border border-hud-border" aria-hidden />
                <span className="min-w-0 flex-1">
                  <span className="block truncate text-[14px] font-semibold">{describeBlock(block)}</span>
                  <span className="block truncate text-[12px] text-text-dimmed">
                    {calendarName(block.calendarId)}
                    {block.reason && ` · ${block.reason}`}
                  </span>
                </span>
                <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
              </button>
            </li>
          ))}
      </ul>

      {adding && (
        <BlockSheet
          initialCalendarId={calendar?.id ?? null}
          onClose={() => setAdding(false)}
          onCreated={() => {
            setAdding(false);
            blocks.reload();
          }}
        />
      )}
      {selected && (
        <TimeBlockSheet
          block={selected}
          onClose={() => setSelected(null)}
          onDeleted={() => {
            setSelected(null);
            blocks.reload();
          }}
        />
      )}
      {override && group && (
        <OverrideSheet
          override={override === 'new' ? undefined : override}
          groups={groupList}
          defaultGroupId={group.id}
          onClose={() => setOverride(null)}
          onSaved={() => {
            setOverride(null);
            overrides.reload();
          }}
        />
      )}
    </div>
  );
}
