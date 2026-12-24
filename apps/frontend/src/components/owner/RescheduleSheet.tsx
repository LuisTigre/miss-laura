import { useState } from 'react';
import { rescheduleAppointment } from '../../api/owner';
import type { OwnerAppointment } from '../../api/types';
import { useSlots } from '../../hooks/useSlots';
import { errorMessage } from '../../lib/errors';
import { dayKeyOf, formatDateLong, formatTime, todayKey } from '../../lib/time';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import SlotPicker from './SlotPicker';
import { t } from '../../i18n';

export default function RescheduleSheet({
  appointment,
  level,
  onClose,
  onDone,
}: {
  appointment: OwnerAppointment;
  level: number;
  onClose: () => void;
  onDone: (updated: OwnerAppointment) => void;
}) {
  const start = dayKeyOf(appointment.startAt);
  const [day, setDay] = useState(start < todayKey() ? todayKey() : start);
  const [slot, setSlot] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const duration = Math.round((new Date(appointment.endAt).getTime() - new Date(appointment.startAt).getTime()) / 60000);

  const query = appointment.groupId
    ? {
        groupId: appointment.groupId,
        ...(appointment.serviceId ? { serviceId: appointment.serviceId } : { durationMinutes: duration }),
        // The same person keeps it, so only their free times.
        ...(appointment.staffId ? { staffId: appointment.staffId } : {}),
      }
    : null;
  const slots = useSlots(query, day, appointment.id);

  const save = async () => {
    if (!slot) return;
    setBusy(true);
    setError(null);
    try {
      onDone(await rescheduleAppointment(appointment.id, slot));
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet
      level={level}
      title={t('o.reschedule')}
      subtitle={`${appointment.clientName} · now ${formatDateLong(appointment.startAt)}, ${formatTime(appointment.startAt)}`}
      onClose={onClose}
    >
      <div className="space-y-4 px-4 pt-4">
        <SlotPicker
          slots={slots}
          day={day}
          onDayChange={(d) => {
            setDay(d);
            setSlot(null);
          }}
          value={slot}
          onChange={setSlot}
          allowCustom
        />
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={!slot || busy} onClick={save}>
          {busy ? t('o.saving') : t('o.moveAppointment')}
        </Button>
      </div>
    </StackSheet>
  );
}
