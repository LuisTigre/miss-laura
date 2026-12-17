import { useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { getAvailability, getService } from '../../api/public';
import type { PublicAppointment, PublicService } from '../../api/types';
import BookingForm from '../../components/public/BookingForm';
import BookingSummary from '../../components/public/BookingSummary';
import MonthCalendar from '../../components/public/MonthCalendar';
import { ContactLine, usePublicBusiness } from '../../components/public/PublicLayout';
import CopyButton from '../../components/ui/CopyButton';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useAsync } from '../../hooks/useAsync';
import { errorStatus } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import {
  addDays,
  formatDay,
  formatDuration,
  formatIn,
  formatTime,
  monthEnd,
  monthStart,
  todayKey,
  visitorZone,
  visitorZoneDiffers,
  type DayKey,
} from '../../lib/time';

export default function ServiceBooking() {
  const { serviceSlug = '' } = useParams();
  const business = usePublicBusiness();
  const service = useAsync(async () => {
    try {
      return await getService(serviceSlug);
    } catch (err) {
      if (errorStatus(err) === 404) return null;
      throw err;
    }
  }, `service:${serviceSlug}`);
  const [confirmed, setConfirmed] = useState<PublicAppointment | null>(null);

  if (confirmed) return <Confirmation booking={confirmed} />;

  if (service.loading && service.data === undefined) return <Spinner />;
  if (service.error) {
    return (
      <>
        <ErrorNotice message={service.error} onRetry={service.reload} />
        <BackLink />
      </>
    );
  }
  if (!service.data) return <NotAvailable />;

  return <Picker key={service.data.slug} business={business} service={service.data} onBooked={setConfirmed} />;
}

function BackLink() {
  return (
    <Link to="/book" className="mb-3 inline-flex items-center gap-1 text-[13px] font-semibold text-text-dimmed hover:text-text-main">
      <span className="material-symbols-outlined text-[18px]">arrow_back</span>
      All services
    </Link>
  );
}

function NotAvailable() {
  return (
    <>
      <EmptyState icon="event_busy" title="This service is not available">
        It may have been removed. Please pick another one.
      </EmptyState>
      <div className="text-center">
        <Link to="/book" className="font-semibold text-brand">
          See all services
        </Link>
      </div>
    </>
  );
}

function Picker({
  business,
  service,
  onBooked,
}: {
  business: ReturnType<typeof usePublicBusiness>;
  service: PublicService;
  onBooked: (b: PublicAppointment) => void;
}) {
  const today = todayKey();
  const lastBookable = addDays(today, business.maxAdvanceDays);
  const [month, setMonth] = useState<DayKey>(monthStart(today));
  const [day, setDay] = useState<DayKey | null>(null);
  const [slot, setSlot] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);

  const from = month > today ? month : today;
  const to = monthEnd(month) < lastBookable ? monthEnd(month) : lastBookable;
  const availability = useAsync(() => getAvailability(service.slug, from, to), `${service.slug}:${from}:${to}`);

  const days = availability.data?.days;
  const freeDays = useMemo(() => new Set(Object.entries(days ?? {}).filter(([, times]) => times.length > 0).map(([d]) => d)), [days]);
  const times = day ? (days?.[day] ?? []) : [];
  const showLocal = visitorZoneDiffers();
  const zone = visitorZone();

  const changeMonth = (next: DayKey) => {
    setMonth(next);
    setDay(null);
    setNotice(null);
  };

  const noTimesThisMonth = availability.data && freeDays.size === 0;

  return (
    <div>
      <BackLink />
      <div className="mb-5 flex items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4">
        <span className="h-11 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: service.color }} aria-hidden />
        <div className="min-w-0">
          <h2 className="font-display text-[18px] font-bold leading-tight">{service.name}</h2>
          {service.description && <p className="mt-0.5 text-[13px] text-text-dimmed">{service.description}</p>}
          <p className="mt-1 text-[13px] font-semibold">
            {formatDuration(service.durationMinutes)} <span className="text-text-dimmed">·</span> {formatMoney(service.priceCents, service.currency)}
            {service.depositCents > 0 && (
              <>
                {' '}
                <span className="text-text-dimmed">·</span> <span className="text-text-dimmed">{formatMoney(service.depositCents, service.currency)} deposit</span>
              </>
            )}
          </p>
        </div>
      </div>

      {notice && (
        <p role="alert" className="mb-4 rounded-xl border border-warning/30 bg-warning/10 px-3.5 py-2.5 text-[14px] font-semibold text-warning">
          {notice}
        </p>
      )}

      <MonthCalendar
        month={month}
        freeDays={freeDays}
        selected={day}
        today={today}
        lastBookable={lastBookable}
        loading={availability.loading}
        onSelect={(d) => {
          setDay(d);
          setNotice(null);
        }}
        onMonthChange={changeMonth}
      />

      <p className="mt-2.5 px-1 text-[12px] text-text-dimmed">Times are shown in Poland time (Europe/Warsaw).</p>

      {availability.error && <ErrorNotice message={availability.error} onRetry={availability.reload} />}
      {availability.loading && !availability.data && <Spinner />}
      {noTimesThisMonth && !day && (
        <p className="mt-4 rounded-xl bg-hover px-4 py-3 text-center text-[14px] text-text-dimmed">No free times this month. Try another month.</p>
      )}
      {!day && freeDays.size > 0 && <p className="mt-4 text-center text-[14px] text-text-dimmed">Pick a day to see free times.</p>}

      {day && (
        <section className="mt-5" aria-label="Choose a time">
          <h3 className="mb-3 font-display text-[15px] font-bold">{formatDay(day, 'EEEE, d MMMM')}</h3>
          <div className="grid grid-cols-3 gap-2.5">
            {times.map((iso) => (
              <button
                key={iso}
                type="button"
                onClick={() => setSlot(iso)}
                className="flex min-h-12 flex-col items-center justify-center rounded-xl border border-hud-border bg-card-bg px-2 py-2 text-[15px] font-bold transition-colors hover:border-brand hover:text-brand active:bg-hover"
              >
                {formatTime(iso)}
                {showLocal && <span className="text-[11px] font-medium text-text-dimmed">{formatIn(iso, 'HH:mm', zone)} your time</span>}
              </button>
            ))}
          </div>
          {times.length === 0 && <p className="text-[14px] text-text-dimmed">No free times on this day.</p>}
        </section>
      )}

      {slot && (
        <BookingForm
          service={service}
          startAt={slot}
          onClose={() => setSlot(null)}
          onBooked={onBooked}
          onTaken={(message) => {
            setSlot(null);
            setNotice(`${message} The times below are up to date.`);
            availability.reload();
          }}
        />
      )}
    </div>
  );
}

function Confirmation({ booking }: { booking: PublicAppointment }) {
  const business = usePublicBusiness();
  const link = `${window.location.origin}/cancel/${booking.cancelToken}`;
  return (
    <div className="text-center">
      <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-success/15 text-success">
        <span className="material-symbols-outlined text-[36px]">check_circle</span>
      </span>
      <h2 className="mt-4 font-display text-[22px] font-extrabold">You're booked!</h2>
      <p className="mt-1 text-[14px] text-text-dimmed">
        See you on {formatIn(booking.startAt, 'EEEE d MMMM')} at {formatTime(booking.startAt)}, {booking.fullName.split(' ')[0]}.
      </p>

      <div className="mt-5 text-left">
        <BookingSummary booking={booking} />
      </div>

      <div className="mt-5 rounded-2xl border border-hud-border bg-card-bg p-4 text-[14px]">
        <p className="font-semibold">Need to cancel?</p>
        <p className="mt-1 text-text-dimmed">Save this link. It is the only way to cancel online.</p>
        <div className="mt-3 flex flex-wrap items-center justify-center gap-2">
          <Link to={`/cancel/${booking.cancelToken}`} className="rounded-xl border border-hud-border px-3 py-2 text-[13px] font-semibold hover:bg-hover">
            Open cancellation page
          </Link>
          <CopyButton text={link} />
        </div>
      </div>

      {(business.contactPhone || business.instagramHandle) && (
        <div className="mt-5 text-[13px] text-text-dimmed">
          <p className="mb-1.5">Questions? Reach {business.name}:</p>
          <ContactLine business={business} />
        </div>
      )}
      <Link to="/book" className="mt-6 inline-block text-[14px] font-semibold text-brand">
        Book another service
      </Link>
    </div>
  );
}
