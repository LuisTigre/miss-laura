import { useMemo, useState } from 'react';
import { listAppointments, listGroups } from '../../api/owner';
import type { AppointmentStatus, OwnerAppointment } from '../../api/types';
import AppointmentRow from '../../components/owner/AppointmentRow';
import AppointmentSheet from '../../components/owner/AppointmentSheet';
import NewAppointmentSheet from '../../components/owner/NewAppointmentSheet';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Segmented from '../../components/ui/Segmented';
import DateHeader from '../../components/ui/DateHeader';
import Spinner from '../../components/ui/Spinner';
import { inputClass } from '../../components/ui/classes';
import { useHeaderAction } from '../../contexts/HeaderActionsContext';
import { useAsync } from '../../hooks/useAsync';
import { addDays, dayKeyOf, dayStart, formatDateLong, todayKey } from '../../lib/time';
import { t } from '../../i18n';

type When = 'upcoming' | 'past';
type StatusFilter = 'ALL' | AppointmentStatus;

export default function AppointmentsPage() {
  const [when, setWhen] = useState<When>('upcoming');
  const [status, setStatus] = useState<StatusFilter>('ALL');
  const [fromDay, setFromDay] = useState('');
  const [toDay, setToDay] = useState('');
  const [selected, setSelected] = useState<OwnerAppointment | null>(null);
  const [creating, setCreating] = useState(false);

  useHeaderAction(t('o.newAppointment'), () => setCreating(true));

  const today = todayKey();
  const data = useAsync(async () => {
    const defaultFrom = when === 'upcoming' ? dayStart(today) : dayStart(addDays(today, -365));
    const defaultTo = when === 'upcoming' ? dayStart(addDays(today, 366)) : dayStart(today);
    const from = fromDay ? dayStart(fromDay) : defaultFrom;
    const to = toDay ? dayStart(addDays(toDay, 1)) : defaultTo;
    const [appointments, ownerGroups] = await Promise.all([
      listAppointments(from, to, status === 'ALL' ? undefined : status),
      listGroups(),
    ]);
    const sorted = [...appointments].sort((a, b) => a.startAt.localeCompare(b.startAt));
    return { appointments: when === 'past' ? sorted.reverse() : sorted, ownerGroups };
  }, `appointments:${when}:${status}:${fromDay}:${toDay}`);

  const groupOf = useMemo(() => new Map((data.data?.ownerGroups ?? []).map((g) => [g.id, g])), [data.data]);
  const groups = useMemo(() => {
    const map = new Map<string, OwnerAppointment[]>();
    for (const a of data.data?.appointments ?? []) {
      const key = dayKeyOf(a.startAt);
      map.set(key, [...(map.get(key) ?? []), a]);
    }
    return [...map.entries()];
  }, [data.data]);

  return (
    <div className="mx-auto w-full max-w-3xl">
      <div className="space-y-3 border-b border-hud-border px-4 py-3">
        <Segmented
          label={t('o.appointments')}
          value={when}
          onChange={setWhen}
          options={[
            { value: 'upcoming', label: t('o.upcoming') },
            { value: 'past', label: t('o.past') },
          ]}
        />
        <div className="grid grid-cols-3 gap-2">
          <label className="block">
            <span className="mb-1 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.status')}</span>
            <select className={`${inputClass} py-2 text-[14px]`} value={status} onChange={(e) => setStatus(e.target.value as StatusFilter)}>
              <option value="ALL">{t('o.all')}</option>
              <option value="AWAITING_PAYMENT">{t('o.awaitingDeposit')}</option>
              <option value="CONFIRMED">{t('o.confirmed')}</option>
              <option value="COMPLETED">{t('o.completed')}</option>
              <option value="NO_SHOW">{t('o.noShow')}</option>
              <option value="CANCELLED">{t('o.cancelled')}</option>
            </select>
          </label>
          <label className="block">
            <span className="mb-1 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.from')}</span>
            <input type="date" className={`${inputClass} py-2 text-[14px]`} value={fromDay} onChange={(e) => setFromDay(e.target.value)} />
          </label>
          <label className="block">
            <span className="mb-1 block text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('o.to')}</span>
            <input type="date" className={`${inputClass} py-2 text-[14px]`} value={toDay} min={fromDay} onChange={(e) => setToDay(e.target.value)} />
          </label>
        </div>
      </div>

      {data.error && <ErrorNotice message={data.error} onRetry={data.reload} />}
      {data.loading && !data.data && <Spinner />}
      {data.data && groups.length === 0 && (
        <EmptyState icon="event_available" title={when === 'upcoming' ? t('o.noUpcomingAppointments') : t('o.noPastAppointments')}>
          {when === 'upcoming' ? t('o.newBookingsFromYourBooking') : t('o.tryADifferentStatusOr')}
        </EmptyState>
      )}
      {groups.map(([day, list]) => (
        <section key={day}>
          <DateHeader label={formatDateLong(dayStart(day))} />
          {list.map((a) => (
            <AppointmentRow key={a.id} appointment={a} color={a.groupId ? groupOf.get(a.groupId)?.color : undefined} groupName={a.groupId ? groupOf.get(a.groupId)?.name : undefined} onClick={() => setSelected(a)} />
          ))}
        </section>
      ))}

      {selected && <AppointmentSheet appointment={selected} onClose={() => setSelected(null)} onChanged={data.reload} />}
      {creating && (
        <NewAppointmentSheet
          onClose={() => setCreating(false)}
          onCreated={() => {
            setCreating(false);
            data.reload();
          }}
        />
      )}
    </div>
  );
}
