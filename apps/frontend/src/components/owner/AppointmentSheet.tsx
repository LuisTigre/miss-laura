import { useState } from 'react';
import { cancelAppointment, listCalendars, listGroups, markDepositPaid, saveOwnerNotes, setAppointmentStatus } from '../../api/owner';
import type { AppointmentStatus, OwnerAppointment } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { STATUS_LABEL } from '../../lib/status';
import { formatDateLong, formatDuration, formatTime } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import CopyButton from '../ui/CopyButton';
import SectionLabel from '../ui/SectionLabel';
import StatusPill from '../ui/StatusPill';
import { inputClass } from '../ui/classes';
import RescheduleSheet from './RescheduleSheet';

interface AppointmentSheetProps {
  appointment: OwnerAppointment;
  level?: number;
  onClose: () => void;
  /** Called after any change so the page behind can refresh. */
  onChanged: () => void;
}

function Line({ icon, children }: { icon: string; children: React.ReactNode }) {
  return (
    <div className="flex items-start gap-3 py-2">
      <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">{icon}</span>
      <div className="min-w-0 flex-1 text-[15px]">{children}</div>
    </div>
  );
}

const STATUS_BUTTONS: AppointmentStatus[] = ['COMPLETED', 'NO_SHOW', 'CONFIRMED'];

export default function AppointmentSheet({ appointment: initial, level = 0, onClose, onChanged }: AppointmentSheetProps) {
  const [appointment, setAppointment] = useState(initial);
  const [notes, setNotes] = useState(initial.ownerNotes ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [rescheduling, setRescheduling] = useState(false);
  const groups = useAsync(listGroups, 'owner-groups');
  const calendars = useAsync(listCalendars, 'owner-calendars');
  const groupName = groups.data?.find((g) => g.id === appointment.groupId)?.name;
  const calendarName = calendars.data?.find((c) => c.id === appointment.calendarId)?.name;

  const run = async (action: () => Promise<OwnerAppointment>) => {
    setBusy(true);
    setError(null);
    try {
      setAppointment(await action());
      onChanged();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  const cancel = async () => {
    const ok = await confirmDialog({
      title: `Cancel ${appointment.clientName}'s appointment?`,
      message: `${formatDateLong(appointment.startAt)} at ${formatTime(appointment.startAt)}. The time becomes free again.`,
      confirmLabel: 'Cancel appointment',
      cancelLabel: 'Keep it',
    });
    if (ok) await run(() => cancelAppointment(appointment.id));
  };

  const cancelled = appointment.status === 'CANCELLED';
  const awaiting = appointment.status === 'AWAITING_PAYMENT';
  const depositPaid = appointment.depositCents > 0 && appointment.paidCents >= appointment.depositCents;
  const depositOpen = appointment.depositCents > 0 && !depositPaid && (awaiting || appointment.status === 'CONFIRMED');
  const duration = Math.round((new Date(appointment.endAt).getTime() - new Date(appointment.startAt).getTime()) / 60000);
  const notesChanged = notes.trim() !== (appointment.ownerNotes ?? '');

  return (
    <>
      <StackSheet level={level} title={appointment.clientName} subtitle={appointment.serviceName ?? 'Time only, no service yet'} actions={<StatusPill status={appointment.status} />} onClose={onClose}>
        <div className="px-4 pt-3">
          <div className="divide-y divide-hud-border">
            <Line icon="event">
              <div className="font-semibold">{formatDateLong(appointment.startAt)}</div>
              <div className="text-[13px] text-text-dimmed">
                {formatTime(appointment.startAt)} – {formatTime(appointment.endAt)} · {formatDuration(duration)}
              </div>
            </Line>
            {(groupName || calendarName) && (
              <Line icon="diversity_3">
                <div className="font-semibold">{groupName ?? 'Group'}</div>
                {calendarName && <div className="text-[13px] text-text-dimmed">Calendar {calendarName}</div>}
              </Line>
            )}
            <Line icon="payments">
              <span className="font-semibold">{formatMoney(appointment.priceCents)}</span>
              {appointment.depositCents > 0 && (
                <div className={`text-[13px] ${depositPaid ? 'text-success' : 'text-warning'}`}>
                  {depositPaid
                    ? `Deposit ${formatMoney(appointment.paidCents)} paid`
                    : awaiting
                      ? `Deposit ${formatMoney(appointment.depositCents)}: waiting for payment${appointment.paymentExpiresAt ? ` until ${formatTime(appointment.paymentExpiresAt)}` : ''}`
                      : `Deposit ${formatMoney(appointment.depositCents)}: not paid yet`}
                </div>
              )}
            </Line>
            {appointment.clientPhone && (
              <Line icon="call">
                <a className="font-semibold text-brand" href={`tel:${appointment.clientPhone}`}>
                  {appointment.clientPhone}
                </a>
              </Line>
            )}
            {appointment.clientEmail && (
              <Line icon="mail">
                <a className="break-all font-semibold text-brand" href={`mailto:${appointment.clientEmail}`}>
                  {appointment.clientEmail}
                </a>
              </Line>
            )}
            {appointment.clientNotes && (
              <Line icon="chat">
                <div className="text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">Client note</div>
                <div className="whitespace-pre-wrap">{appointment.clientNotes}</div>
              </Line>
            )}
          </div>

          <SectionLabel className="mb-1.5 mt-5">Your notes</SectionLabel>
          <textarea
            className={`${inputClass} min-h-20 resize-none`}
            value={notes}
            placeholder="Only you see this"
            onChange={(e) => setNotes(e.target.value)}
            maxLength={2000}
          />
          {notesChanged && (
            <Button small className="mt-2" disabled={busy} onClick={() => run(() => saveOwnerNotes(appointment.id, notes.trim()))}>
              Save notes
            </Button>
          )}

          {depositOpen && (
            <div className="mt-5 space-y-2">
              <Button block disabled={busy} onClick={() => run(() => markDepositPaid(appointment.id))}>
                <span className="material-symbols-outlined text-[18px]">paid</span>
                Mark deposit as paid
              </Button>
              {awaiting && (
                <Button block variant="soft" disabled={busy} onClick={() => run(() => setAppointmentStatus(appointment.id, 'CONFIRMED'))}>
                  Confirm without deposit
                </Button>
              )}
            </div>
          )}

          {!cancelled && (
            <>
              {!awaiting && <SectionLabel className="mb-1.5 mt-5">Mark as</SectionLabel>}
              <div className={`grid grid-cols-3 gap-2 ${awaiting ? 'hidden' : ''}`}>
                {STATUS_BUTTONS.map((status) => (
                  <Button
                    key={status}
                    small
                    variant={appointment.status === status ? 'primary' : 'soft'}
                    disabled={busy || appointment.status === status}
                    onClick={() => run(() => setAppointmentStatus(appointment.id, status))}
                  >
                    {STATUS_LABEL[status]}
                  </Button>
                ))}
              </div>
              <div className="mt-4 grid grid-cols-2 gap-2">
                <Button variant="soft" disabled={busy || appointment.status !== 'CONFIRMED'} onClick={() => setRescheduling(true)}>
                  <span className="material-symbols-outlined text-[18px]">edit_calendar</span>
                  Reschedule
                </Button>
                <Button variant="danger" disabled={busy} onClick={cancel}>
                  <span className="material-symbols-outlined text-[18px]">event_busy</span>
                  Cancel
                </Button>
              </div>
            </>
          )}

          <div className="mt-4 flex items-center justify-between text-[12px] text-text-dimmed">
            <span>{appointment.source === 'PUBLIC' ? 'Booked online' : 'Added by you'}</span>
            {!cancelled && <CopyButton text={`${window.location.origin}/cancel/${appointment.cancelToken}`} label="Copy client link" />}
          </div>

          {error && (
            <p role="alert" className="mt-4 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
              {error}
            </p>
          )}
        </div>
      </StackSheet>
      {rescheduling && (
        <RescheduleSheet
          appointment={appointment}
          level={level + 1}
          onClose={() => setRescheduling(false)}
          onDone={(updated) => {
            setAppointment(updated);
            setRescheduling(false);
            onChanged();
          }}
        />
      )}
    </>
  );
}

