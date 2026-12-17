import { Link } from 'react-router-dom';
import { getServices } from '../../api/public';
import { usePublicBusiness } from '../../components/public/PublicLayout';
import ReviewsSection from '../../components/public/ReviewsSection';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useAsync } from '../../hooks/useAsync';
import { formatDuration } from '../../lib/time';
import { formatMoney } from '../../lib/money';

/** The page clients open from the Instagram or WhatsApp link: pick a service. */
export default function BookingHome() {
  const business = usePublicBusiness();
  const { data: services, error, loading, reload } = useAsync(getServices, 'services');

  return (
    <div>
      {business.intro && <p className="mb-5 whitespace-pre-line text-[15px] leading-relaxed text-text-dimmed">{business.intro}</p>}
      <h2 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">Choose a service</h2>

      {loading && !services && <Spinner />}
      {error && <ErrorNotice message={error} onRetry={reload} />}
      {services && services.length === 0 && (
        <EmptyState icon="event_busy" title="No services to book yet">
          Please check back soon.
        </EmptyState>
      )}

      <ul className="space-y-3">
        {services?.map((service) => (
          <li key={service.slug}>
            <Link
              to={`/book/${service.slug}`}
              className="flex items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4 transition-colors hover:border-brand/60 active:bg-hover"
            >
              <span className="h-11 w-1.5 shrink-0 rounded-full" style={{ backgroundColor: service.color }} aria-hidden />
              <span className="min-w-0 flex-1">
                <span className="block font-display text-[16px] font-bold leading-tight">{service.name}</span>
                {service.description && <span className="mt-0.5 line-clamp-2 block text-[13px] text-text-dimmed">{service.description}</span>}
                <span className="mt-1.5 block text-[13px] font-semibold text-text-main">
                  {formatDuration(service.durationMinutes)} <span className="text-text-dimmed">·</span> {formatMoney(service.priceCents, service.currency)}
                  {service.depositCents > 0 && <span className="font-normal text-text-dimmed"> · {formatMoney(service.depositCents, service.currency)} deposit</span>}
                </span>
              </span>
              <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
            </Link>
          </li>
        ))}
      </ul>

      <ReviewsSection />
    </div>
  );
}
