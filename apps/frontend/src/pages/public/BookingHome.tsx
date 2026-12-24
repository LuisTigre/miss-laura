import { Link } from 'react-router-dom';
import { getLinks } from '../../api/public';
import { usePublicBusiness } from '../../components/public/PublicLayout';
import { publicScopeKey } from '../../lib/publicScope';
import ReviewsSection from '../../components/public/ReviewsSection';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import { useAsync } from '../../hooks/useAsync';
import { t } from '../../i18n';

/** The index of the booking links the business chose to list. Unlisted links are only reachable by their address. */
export default function BookingHome() {
  const business = usePublicBusiness();
  const { data: links, error, loading, reload } = useAsync(getLinks, `links:${publicScopeKey()}`);

  return (
    <div>
      {business.intro && <p className="mb-5 whitespace-pre-line text-[15px] leading-relaxed text-text-dimmed">{business.intro}</p>}
      <h2 className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.home.title')}</h2>

      {loading && !links && <Spinner />}
      {error && <ErrorNotice message={error} onRetry={reload} />}
      {links && links.length === 0 && (
        <EmptyState icon="event_busy" title={t('public.home.personalOnlyTitle')}>
          {t('public.home.personalOnlyBody', { business: business.name })}
        </EmptyState>
      )}

      <ul className="space-y-3">
        {links?.map((link) => (
          <li key={link.slug}>
            <Link
              to={`/book/${link.slug}`}
              className="flex items-center gap-3.5 rounded-2xl border border-hud-border bg-card-bg p-4 transition-colors hover:border-brand/60 active:bg-hover"
            >
              <span className="min-w-0 flex-1">
                <span className="block font-display text-[16px] font-bold leading-tight">{link.name}</span>
                {link.description && <span className="mt-0.5 line-clamp-2 block text-[13px] text-text-dimmed">{link.description}</span>}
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
