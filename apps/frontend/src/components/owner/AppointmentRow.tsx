import type { OwnerAppointment } from '../../api/types';
import { formatMoney } from '../../lib/money';
import { formatDateShort, formatTime } from '../../lib/time';
import StatusPill from '../ui/StatusPill';
import { t } from '../../i18n';

/** One appointment in a list: time, client, service, status. */
export default function AppointmentRow({ appointment, color, groupName, onClick, showDate = false }: {
  appointment: OwnerAppointment;
  color?: string;
  groupName?: string;
  onClick: () => void;
  showDate?: boolean;
}) {
  const cancelled = appointment.status === 'CANCELLED';
  return (
    <button
      type="button"
      onClick={onClick}
      className="flex w-full items-center gap-3 border-b border-hud-border px-4 py-3 text-left transition-colors hover:bg-hover"
    >
      <span className="h-10 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: color ?? 'var(--brand)' }} aria-hidden />
      <span className="min-w-12 shrink-0 text-[14px] font-bold tabular-nums">
        {showDate && <span className="block text-[11px] font-semibold text-text-dimmed">{formatDateShort(appointment.startAt)}</span>}
        {formatTime(appointment.startAt)}
      </span>
      <span className={`min-w-0 flex-1 ${cancelled ? 'opacity-60' : ''}`}>
        <span className="block truncate text-[15px] font-semibold">{appointment.clientName}</span>
        <span className="block truncate text-[12px] text-text-dimmed">
          {appointment.serviceName ?? t('o.timeOnly')} · {formatMoney(appointment.totalCents)}
          {appointment.staffName && ` · ${appointment.staffName}`}
          {groupName && ` · ${groupName}`}
        </span>
      </span>
      <StatusPill status={appointment.status} />
    </button>
  );
}
