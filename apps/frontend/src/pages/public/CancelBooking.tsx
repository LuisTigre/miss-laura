import { useEffect, useState } from 'react';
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
      <EmptyState icon="link_off" title="We could not find this booking">
        The link may be incomplete. Please check the message you saved or contact {business.name}.
      </EmptyState>
    );
  }

  const booking = updated ?? loaded.data;
  const cancelled = booking.status === 'CANCELLED';
  const awaiting = booking.status === 'AWAITING_PAYMENT';
  const justPaid = returnedFromPayment && booking.status === 'CONFIRMED' && booking.paidCents > 0;

  const cancel = async () => {
    const ok = await confirmDialog({
      title: 'Cancel this booking?',
      message: `${booking.serviceName}, ${formatDateLong(booking.startAt)} at ${formatTime(booking.startAt)}.`,
      confirmLabel: 'Yes, cancel it',
      cancelLabel: 'Keep it',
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
        {cancelled ? 'Booking cancelled' : awaiting ? (returnedFromPayment ? 'Confirming your payment' : 'Waiting for your deposit') : justPaid ? 'Payment received' : 'Your booking'}
      </h2>
      <p className="mb-4 text-[14px] text-text-dimmed">
        {cancelled
          ? 'This booking is cancelled. The time is free again.'
          : awaiting
            ? returnedFromPayment
              ? 'This takes a few seconds. You can keep this page open.'
              : `Pay the deposit to keep your time${booking.paymentExpiresAt ? `. It is held until ${formatTime(booking.paymentExpiresAt)}` : ''}.`
            : justPaid
              ? `Thank you, ${booking.fullName.split(' ')[0]}. You are booked, and a confirmation is on its way.`
              : `For ${booking.fullName}.`}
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
          Pay deposit {formatMoney(booking.depositCents, booking.currency)}
        </a>
      )}
      {!cancelled && !awaiting && (
        <p className="mt-4 text-[13px] text-text-dimmed">
          You can cancel online until {booking.cancellationNoticeHours === 0 ? 'the moment of the visit' : `${booking.cancellationNoticeHours} hours before it`}.
        </p>
      )}
      {!cancelled && booking.cancellable && (
        <div className="mt-5">
          <Button variant="danger" block disabled={busy} onClick={cancel}>
            {busy ? 'Cancelling…' : awaiting ? 'Drop this booking' : 'Cancel this booking'}
          </Button>
        </div>
      )}
      {!cancelled && !awaiting && !booking.cancellable && (
        <div className="mt-5 rounded-2xl border border-hud-border bg-card-bg p-4 text-[14px]">
          <p className="font-semibold">This booking can no longer be cancelled online</p>
          <p className="mt-1 text-text-dimmed">{booking.cancellationMessage ?? 'Please contact us directly.'}</p>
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
          {cancelled ? 'Book a new time' : 'Back to booking'}
        </Link>
      </div>
    </div>
  );
}
