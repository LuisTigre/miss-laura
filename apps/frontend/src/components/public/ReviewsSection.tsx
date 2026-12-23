import { useState } from 'react';
import { getReviews } from '../../api/public';
import { useAsync } from '../../hooks/useAsync';
import Button from '../ui/Button';
import Stars from '../ui/Stars';
import { usePublicBusiness } from './PublicLayout';
import ReviewCard from './ReviewCard';
import { t } from '../../i18n';

const PREVIEW = 3;

/** The average rating and the latest reviews, on the page clients open to book. Nothing is shown until there is a review. */
export default function ReviewsSection() {
  const business = usePublicBusiness();
  const reviews = useAsync(() => getReviews(20), 'public-reviews');
  const [all, setAll] = useState(false);

  const data = reviews.data;
  if (!data || data.count === 0) return null;
  const shown = all ? data.reviews : data.reviews.slice(0, PREVIEW);

  return (
    <section className="mt-8" aria-labelledby="reviews-title">
      <h2 id="reviews-title" className="mb-3 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">
        {t('public.reviews.title')}
      </h2>
      <div className="mb-3 flex items-center gap-3 rounded-2xl border border-hud-border bg-card-bg p-4">
        <div className="font-display text-[34px] font-extrabold leading-none">{data.average.toFixed(1)}</div>
        <div>
          <Stars rating={data.average} size={20} label={t('public.reviews.average', { value: data.average.toFixed(1) })} />
          <div className="mt-0.5 text-[12px] text-text-dimmed">
            {data.count} {data.count === 1 ? 'review' : 'reviews'}
          </div>
        </div>
      </div>
      <div className="space-y-3">
        {shown.map((review) => (
          <ReviewCard key={review.id} review={review} businessName={business.name} />
        ))}
      </div>
      {!all && data.reviews.length > PREVIEW && (
        <Button block variant="soft" className="mt-3" onClick={() => setAll(true)}>
          {t('public.reviews.showAll')}
        </Button>
      )}
    </section>
  );
}
