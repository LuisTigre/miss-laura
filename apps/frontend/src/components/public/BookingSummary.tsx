import type { PublicAppointment } from '../../api/types';
import { formatDateLong, formatTime } from '../../lib/time';
import { formatMoney } from '../../lib/money';

function Row({ icon, label, children }: { icon: string; label: string; children: React.ReactNode }) {
  return (
    <div className="flex items-start gap-3 py-2.5">
      <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">{icon}</span>
      <div className="min-w-0">
        <div className="text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{label}</div>
        <div className="text-[15px] font-semibold">{children}</div>
      </div>
    </div>
  );
}

/** What was booked: service, day, time, price. Times are Poland time. */
export default function BookingSummary({ booking }: { booking: Pick<PublicAppointment, 'serviceName' | 'startAt' | 'endAt' | 'priceCents' | 'currency'> }) {
  return (
    <div className="divide-y divide-hud-border rounded-2xl border border-hud-border bg-card-bg px-4">
      <Row icon="content_cut" label="Service">
        {booking.serviceName}
      </Row>
      <Row icon="event" label="Date">
        {formatDateLong(booking.startAt)}
      </Row>
      <Row icon="schedule" label="Time (Poland)">
        {formatTime(booking.startAt)} – {formatTime(booking.endAt)}
      </Row>
      <Row icon="payments" label="Price">
        {formatMoney(booking.priceCents, booking.currency)}
      </Row>
    </div>
  );
}
