import type { PublicAppointment } from '../../api/types';
import { formatDateLong, formatTime, zoneCity } from '../../lib/time';
import { formatMoney } from '../../lib/money';
import { t } from '../../i18n';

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
      <Row icon="content_cut" label={t('public.summary.service')}>
        {booking.serviceName}
      </Row>
      {booking.staffName && (
        <Row icon="person" label={t('public.summary.with')}>
          {booking.staffName}
        </Row>
      )}
      <Row icon="event" label={t('public.summary.date')}>
        {formatDateLong(booking.startAt)}
      </Row>
      <Row icon="schedule" label={t('public.summary.time', { city: zoneCity() })}>
        {formatTime(booking.startAt)} – {formatTime(booking.endAt)}
      </Row>
      {showPrice && (
        <Row icon="payments" label={t('public.summary.price')}>
          {formatMoney(booking.priceCents, booking.currency)}
        </Row>
      )}
      {agreed !== null && (
        <Row icon="payments" label={t('public.summary.agreedPrice')}>
          {formatMoney(agreed, booking.currency)}
        </Row>
      )}
      {booking.paymentMode === 'MANUAL' && (
        <Row icon="account_balance" label={t('public.summary.payment')}>
          {t('public.summary.cashOrTransfer')}
          {instructions && <span className="mt-0.5 block whitespace-pre-line text-[14px] font-normal text-text-dimmed">{instructions}</span>}
        </Row>
      )}
      {(booking.answers ?? []).length > 0 && (
        <Row icon="quiz" label={t('public.summary.yourAnswers')}>
          <ul className="space-y-0.5 text-[14px] font-normal">
            {(booking.answers ?? []).map((line) => (
              <li key={line}>{line}</li>
            ))}
          </ul>
        </Row>
      )}
      {deposit > 0 && (
        <Row icon="verified_user" label={t('public.summary.deposit')}>
          {formatMoney(deposit, booking.currency)}{' '}
          <span className={`text-[13px] font-semibold ${paid ? 'text-success' : 'text-warning'}`}>
            {paid ? t('public.summary.paid') : booking.status === 'AWAITING_PAYMENT' ? t('public.summary.waiting') : booking.paymentMode === 'MANUAL' ? t('public.summary.dueManual') : t('public.summary.due')}
          </span>
        </Row>
      )}
    </div>
  );
}
