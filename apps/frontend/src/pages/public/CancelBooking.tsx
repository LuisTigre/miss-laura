import { useEffect, useState } from 'react';
import { serverTextOrNull } from '../../i18n/server';
import { Link, useParams, useSearchParams } from 'react-router-dom';
import { cancelBooking, getBooking } from '../../api/public';
import BookingSummary from '../../components/public/BookingSummary';
import { ContactLine, usePublicBusiness } from '../../components/public/PublicLayout';
import { confirmDialog } from '../../components/Shared/confirmDialog';
import Button from '../../components/ui/Button';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage, errorStatus } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDateLong, formatTime } from '../../lib/time';
import type { PublicAppointment } from '../../api/types';
import { businessHome } from '../../lib/publicScope';
import { t } from '../../i18n';

/** Reached from the link in the booking confirmation. No sign-in; the token in the link is the key. */
export default function CancelBooking() {
  const { token = '' } = useParams();
  const business = usePublicBusiness();
  const loaded = useAsync(async () => {
    try {
      return await getBooking(token);
    } catch (err) {
      if (errorStatus(err) === 404) return null;
      throw err;
    }
  }, `booking:${token}`);
  const [updated, setUpdated] = useState<PublicAppointment | null>(null);
  const [params] = useSearchParams();
  const returnedFromPayment = params.get('paid') === '1';
  const waitingForMoney = (updated ?? loaded.data)?.status === 'AWAITING_PAYMENT';
  const reload = loaded.reload;
  useEffect(() => {
    if (!waitingForMoney || !returnedFromPayment) return;
    const timer = window.setInterval(reload, 3000);
    return () => window.clearInterval(timer);
  }, [waitingForMoney, returnedFromPayment, reload]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (loaded.loading && loaded.data === undefined) return <Spinner />;
  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (loaded.data === null || loaded.data === undefined) {
    return (
      <EmptyState icon="link_off" title={t('public.cancel.notFoundTitle')}>
        {t('public.cancel.notFoundBody', { business: business.name })}
      </EmptyState>
    );
  }

  const booking = updated ?? loaded.data;
  const cancelled = booking.status === 'CANCELLED';
  const awaiting = booking.status === 'AWAITING_PAYMENT';
  const justPaid = returnedFromPayment && booking.status === 'CONFIRMED' && booking.paidCents > 0;

  const cancel = async () => {
    const ok = await confirmDialog({
      title: t('public.cancel.confirmTitle'),
      message: t('public.cancel.confirmMessage', { service: booking.serviceName, date: formatDateLong(booking.startAt), time: formatTime(booking.startAt) }),
      confirmLabel: t('public.cancel.yesCancel'),
      cancelLabel: t('public.cancel.keep'),
    });
    if (!ok) return;
    setBusy(true);
    setError(null);
    try {
      setUpdated(await cancelBooking(token));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <h2 className="mb-1 font-display text-[22px] font-extrabold">
        {cancelled
          ? t('public.cancel.cancelled')
          : awaiting
            ? returnedFromPayment
              ? t('public.cancel.confirmingPayment')
              : t('public.cancel.waitingDeposit')
            : justPaid
              ? t('public.cancel.paymentReceived')
              : t('public.cancel.yourBooking')}
      </h2>
      <p className="mb-4 text-[14px] text-text-dimmed">
        {cancelled
          ? t('public.cancel.cancelledBody')
          : awaiting
            ? returnedFromPayment
              ? t('public.cancel.fewSeconds')
              : booking.paymentExpiresAt
                ? t('public.cancel.payToKeepUntil', { time: formatTime(booking.paymentExpiresAt) })
                : t('public.cancel.payToKeep')
            : justPaid
              ? t('public.cancel.thanksBooked', { name: booking.fullName.split(' ')[0] })
              : t('public.cancel.forName', { name: booking.fullName })}
      </p>
      {awaiting && returnedFromPayment && <Spinner />}

      <div className={cancelled ? 'opacity-60' : ''}>
        <BookingSummary booking={booking} />
      </div>

      {awaiting && booking.paymentUrl && (
        <a
          href={booking.paymentUrl}
          className="mt-5 flex h-11 w-full items-center justify-center gap-1.5 rounded-xl bg-brand px-4 text-[14px] font-bold text-on-brand transition-all hover:opacity-90 active:scale-[0.98]"
        >
          <span className="material-symbols-outlined text-[18px]">lock</span>
          {t('public.cancel.payDeposit', { amount: formatMoney(booking.depositCents, booking.currency) })}
        </a>
      )}
      {!cancelled && !awaiting && (
        <p className="mt-4 text-[13px] text-text-dimmed">
          {booking.cancellationNoticeHours === 0
            ? t('public.cancel.untilVisit')
            : t('public.cancel.untilHours', { count: booking.cancellationNoticeHours })}
        </p>
      )}
      {!cancelled && booking.cancellable && (
        <div className="mt-5">
          <Button variant="danger" block disabled={busy} onClick={cancel}>
            {busy ? t('public.cancel.cancelling') : awaiting ? t('public.cancel.drop') : t('public.cancel.cancelThis')}
          </Button>
        </div>
      )}
      {!cancelled && !awaiting && !booking.cancellable && (
        <div className="mt-5 rounded-2xl border border-hud-border bg-card-bg p-4 text-[14px]">
          <p className="font-semibold">{t('public.cancel.tooLate')}</p>
          <p className="mt-1 text-text-dimmed">{serverTextOrNull(booking.cancellationMessage) ?? t('public.cancel.contactUs')}</p>
          {(business.contactPhone || business.instagramHandle) && (
            <div className="mt-3">
              <ContactLine business={business} />
            </div>
          )}
        </div>
      )}
      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}

      <div className="mt-6 text-center">
        <Link to={businessHome(business)} className="text-[14px] font-semibold text-brand">
          {cancelled ? t('public.cancel.bookNew') : t('public.backToBooking')}
        </Link>
      </div>
    </div>
  );
}
