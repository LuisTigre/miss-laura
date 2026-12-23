import type { PublicAppointment } from '../../api/types';
import { formatDateLong, formatTime, zoneCity } from '../../lib/time';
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

/** What was booked: service, day, time, and the price unless the link hides prices. Times are the business's time zone. */
export default function BookingSummary({
  booking,
}: {
  booking: Pick<PublicAppointment, 'serviceName' | 'startAt' | 'endAt' | 'priceCents' | 'currency'> & Partial<Pick<PublicAppointment, 'status' | 'depositCents' | 'paidCents' | 'showPrices' | 'agreedPriceCents' | 'paymentMode' | 'manualPaymentInstructions' | 'answers' | 'staffName'>>;
}) {
  const deposit = booking.depositCents ?? 0;
  const agreed = booking.agreedPriceCents ?? null;
  const showPrice = agreed === null && booking.showPrices !== false && booking.priceCents > 0;
  const instructions = booking.manualPaymentInstructions ?? null;
  const paid = (booking.paidCents ?? 0) >= deposit;
  return (
    <div className="divide-y divide-hud-border rounded-2xl border border-hud-border bg-card-bg px-4">
      <Row icon="content_cut" label="Service">
        {booking.serviceName}
      </Row>
      {booking.staffName && (
        <Row icon="person" label="With">
          {booking.staffName}
        </Row>
      )}
      <Row icon="event" label="Date">
        {formatDateLong(booking.startAt)}
      </Row>
      <Row icon="schedule" label={`Time (${zoneCity()})`}>
        {formatTime(booking.startAt)} – {formatTime(booking.endAt)}
      </Row>
      {showPrice && (
        <Row icon="payments" label="Price">
          {formatMoney(booking.priceCents, booking.currency)}
        </Row>
      )}
      {agreed !== null && (
        <Row icon="payments" label="Agreed price">
          {formatMoney(agreed, booking.currency)}
        </Row>
      )}
      {booking.paymentMode === 'MANUAL' && (
        <Row icon="account_balance" label="Payment">
          Cash or bank transfer
          {instructions && <span className="mt-0.5 block whitespace-pre-line text-[14px] font-normal text-text-dimmed">{instructions}</span>}
        </Row>
      )}
      {(booking.answers ?? []).length > 0 && (
        <Row icon="quiz" label="Your answers">
          <ul className="space-y-0.5 text-[14px] font-normal">
            {(booking.answers ?? []).map((line) => (
              <li key={line}>{line}</li>
            ))}
          </ul>
        </Row>
      )}
      {deposit > 0 && (
        <Row icon="verified_user" label="Deposit">
          {formatMoney(deposit, booking.currency)}{' '}
          <span className={`text-[13px] font-semibold ${paid ? 'text-success' : 'text-warning'}`}>
            {paid ? 'paid' : booking.status === 'AWAITING_PAYMENT' ? 'waiting for payment' : booking.paymentMode === 'MANUAL' ? 'due by cash or transfer' : 'due'}
          </span>
        </Row>
      )}
    </div>
  );
}
