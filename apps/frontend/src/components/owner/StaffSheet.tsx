import { useState } from 'react';
import { createStaff, deleteStaff, updateStaff } from '../../api/owner';
import type { OwnerService, StaffHours, StaffInput, StaffMember } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { DAY_NAMES, STAFF_COLORS, hhmm } from '../../lib/staff';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import TimeField from '../ui/TimeField';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';

interface Props {
  staff?: StaffMember;
  /** Where a new staff member goes in the list. */
  nextSortOrder: number;
  services: OwnerService[];
  onClose: () => void;
  onSaved: () => void;
}

/** One staff member: name, colour, the services they do and their own weekly hours. */
export default function StaffSheet({ staff, nextSortOrder, services, onClose, onSaved }: Props) {
  const [name, setName] = useState(staff?.name ?? '');
  const [color, setColor] = useState(staff?.color ?? STAFF_COLORS[nextSortOrder % STAFF_COLORS.length]);
  const [active, setActive] = useState(staff?.active ?? true);
  const [allServices, setAllServices] = useState(staff?.allServices ?? true);
  const [serviceIds, setServiceIds] = useState<string[]>(staff?.serviceIds ?? []);
  const [ownHours, setOwnHours] = useState((staff?.hours.length ?? 0) > 0);
  const [hours, setHours] = useState<StaffHours[]>(
    staff?.hours.map((h) => ({ ...h, startTime: hhmm(h.startTime), endTime: hhmm(h.endTime) })) ?? [],
  );
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const toggleService = (id: string) =>
    setServiceIds((ids) => (ids.includes(id) ? ids.filter((x) => x !== id) : [...ids, id]));

  const dayOn = (day: number) => hours.some((h) => h.dayOfWeek === day);
  const toggleDay = (day: number) =>
    setHours((list) =>
      dayOn(day) ? list.filter((h) => h.dayOfWeek !== day) : [...list, { dayOfWeek: day, startTime: '09:00', endTime: '17:00' }],
    );
  const setTime = (day: number, key: 'startTime' | 'endTime', value: string) =>
    setHours((list) => list.map((h) => (h.dayOfWeek === day ? { ...h, [key]: value } : h)));

  const save = async () => {
    if (!name.trim()) return setError('Please enter a name.');
    if (!allServices && serviceIds.length === 0) return setError('Choose at least one service, or let them do every service.');
    const chosenHours = ownHours ? hours : [];
    if (ownHours && chosenHours.length === 0) return setError('Choose at least one working day, or let them follow the business hours.');
    if (chosenHours.some((h) => h.endTime <= h.startTime)) return setError('Each working day must end after it starts.');
    const input: StaffInput = {
      name: name.trim(),
      color,
      active,
      sortOrder: staff?.sortOrder ?? nextSortOrder,
      allServices,
      serviceIds: allServices ? [] : serviceIds,
      hours: chosenHours,
    };
    setBusy(true);
    setError(null);
    try {
      if (staff) await updateStaff(staff.id, input);
      else await createStaff(input);
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!staff || !window.confirm(`Remove ${staff.name}? Their appointments stay, with their name.`)) return;
    setBusy(true);
    try {
      await deleteStaff(staff.id);
      onSaved();
    } catch (e) {
      setError(errorMessage(e));
      setBusy(false);
    }
  };

  return (
    <StackSheet
      title={staff ? staff.name : 'New staff member'}
      onClose={onClose}
      actions={
        <Button small disabled={busy} onClick={save}>
          Save
        </Button>
      }
    >
      <div className="space-y-5 p-4">
        {error && <ErrorNotice message={error} />}
        <Field label="Name">
          <input className={inputClass} value={name} maxLength={80} onChange={(e) => setName(e.target.value)} placeholder="e.g. Ana" />
        </Field>
        <div>
          <SectionLabel className="mb-2">Color in the calendar</SectionLabel>
          <div className="flex flex-wrap gap-2.5">
            {STAFF_COLORS.map((c) => (
              <button
                key={c}
                type="button"
                aria-label={`Color ${c}`}
                aria-pressed={c === color}
                onClick={() => setColor(c)}
                className={`h-8 w-8 rounded-full ring-offset-2 ring-offset-[var(--bg-elevated)] ${c === color ? 'ring-2 ring-text-main' : ''}`}
                style={{ backgroundColor: c }}
              />
            ))}
          </div>
        </div>
        <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
          <div>
            <div className="text-[14px] font-semibold">Takes bookings</div>
            <div className="text-[12px] text-text-dimmed">Turned off, they get no new bookings and clients cannot choose them.</div>
          </div>
          <Toggle checked={active} onChange={setActive} label="Takes bookings" />
        </div>

        <div>
          <SectionLabel className="mb-2">Services</SectionLabel>
          <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
            <div className="text-[14px] font-semibold">Every service</div>
            <Toggle checked={allServices} onChange={setAllServices} label="Every service" />
          </div>
          {!allServices && (
            <ul className="mt-2 space-y-1">
              {services.map((s) => (
                <li key={s.id}>
                  <label className="flex cursor-pointer items-center gap-3 rounded-xl px-2 py-2 hover:bg-hover">
                    <input type="checkbox" checked={serviceIds.includes(s.id)} onChange={() => toggleService(s.id)} className="h-4 w-4 accent-[var(--brand)]" />
                    <span className="h-2.5 w-2.5 rounded-full" style={{ backgroundColor: s.color }} />
                    <span className="text-[14px]">{s.name}</span>
                  </label>
                </li>
              ))}
            </ul>
          )}
        </div>

        <div>
          <SectionLabel className="mb-2">Working hours</SectionLabel>
          <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
            <div>
              <div className="text-[14px] font-semibold">Own hours</div>
              <div className="text-[12px] text-text-dimmed">Off: they work whenever the business takes bookings.</div>
            </div>
            <Toggle checked={ownHours} onChange={setOwnHours} label="Own hours" />
          </div>
          {ownHours && (
            <ul className="mt-2 space-y-1">
              {DAY_NAMES.map((day, i) => {
                const n = i + 1;
                const h = hours.find((x) => x.dayOfWeek === n);
                return (
                  <li key={day} className="flex min-h-11 items-center gap-3 px-1">
                    <label className="flex w-32 cursor-pointer items-center gap-2">
                      <input type="checkbox" checked={!!h} onChange={() => toggleDay(n)} className="h-4 w-4 accent-[var(--brand)]" />
                      <span className="text-[14px]">{day}</span>
                    </label>
                    {h ? (
                      <span className="flex items-center gap-1">
                        <TimeField bare value={h.startTime} onChange={(v) => setTime(n, 'startTime', v)} label={`${day} start`} />
                        <span className="text-text-dimmed">–</span>
                        <TimeField bare value={h.endTime} onChange={(v) => setTime(n, 'endTime', v)} label={`${day} end`} />
                      </span>
                    ) : (
                      <span className="text-[13px] text-text-dimmed">Off</span>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
          <p className="mt-2 text-[12px] text-text-dimmed">
            Clients only see times inside both the business's slots and these hours. You can still book them at any time yourself.
          </p>
        </div>

        {staff && (
          <Button variant="danger" block disabled={busy} onClick={remove}>
            Remove {staff.name}
          </Button>
        )}
      </div>
    </StackSheet>
  );
}
