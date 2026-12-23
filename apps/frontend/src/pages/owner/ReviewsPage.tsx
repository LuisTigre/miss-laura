import { useState } from 'react';
import { listReviews, replyToReview, setReviewHidden } from '../../api/owner';
import type { OwnerReview } from '../../api/types';
import Button from '../../components/ui/Button';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import Stars from '../../components/ui/Stars';
import { inputClass } from '../../components/ui/classes';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { formatIn } from '../../lib/time';
import { t } from '../../i18n';

function ReviewRow({ review, onChanged }: { review: OwnerReview; onChanged: () => void }) {
  const [editing, setEditing] = useState(false);
  const [reply, setReply] = useState(review.ownerReply ?? '');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const run = async (action: () => Promise<unknown>) => {
    setBusy(true);
    setError(null);
    try {
      await action();
      onChanged();
      return true;
    } catch (err) {
      setError(errorMessage(err));
      return false;
    } finally {
      setBusy(false);
    }
  };

  const saveReply = async () => {
    if (await run(() => replyToReview(review.id, reply))) setEditing(false);
  };

  return (
    <li className={`border-b border-hud-border px-4 py-4 ${review.hidden ? 'opacity-70' : ''}`}>
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <Stars rating={review.rating} size={18} />
            {review.hidden && <span className="rounded-full bg-hover px-2 py-0.5 text-[11px] font-bold text-text-dimmed">{t('o.hiddenFromThePublicPage')}</span>}
          </div>
          <div className="mt-1 text-[13px] font-semibold">{review.clientName}</div>
          <div className="text-[12px] text-text-dimmed">
            {review.serviceName} · visit {formatIn(review.appointmentStartAt, 'd MMM yyyy')} · reviewed {formatIn(review.createdAt, 'd MMM yyyy')}
          </div>
        </div>
      </div>
      {review.comment ? (
        <p className="mt-2 whitespace-pre-line text-[14px] leading-relaxed">{review.comment}</p>
      ) : (
        <p className="mt-2 text-[13px] italic text-text-dimmed">{t('o.noComment')}</p>
      )}

      {review.ownerReply && !editing && (
        <div className="mt-3 rounded-xl bg-brand/10 px-3.5 py-2.5">
          <div className="text-[11px] font-extrabold uppercase tracking-[1.5px] text-brand">{t('o.yourReply')}</div>
          <p className="mt-1 whitespace-pre-line text-[13px] leading-relaxed">{review.ownerReply}</p>
        </div>
      )}

      {editing && (
        <div className="mt-3 space-y-2">
          <textarea
            className={`${inputClass} min-h-[88px] resize-y`}
            aria-label={t('o.yourReply')}
            maxLength={1000}
            value={reply}
            disabled={busy}
            onChange={(e) => setReply(e.target.value)}
            placeholder={t('o.thankThemOrAnswerWhat')}
          />
          <div className="flex gap-2">
            <Button small disabled={busy} onClick={saveReply}>
              {busy ? t('o.saving') : reply.trim() ? t('o.postReply') : t('o.removeReply')}
            </Button>
            <Button
              small
              variant="ghost"
              disabled={busy}
              onClick={() => {
                setEditing(false);
                setReply(review.ownerReply ?? '');
              }}
            >
              {t('o.cancel')}
            </Button>
          </div>
        </div>
      )}

      {error && (
        <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">
          {error}
        </p>
      )}

      {!editing && (
        <div className="mt-3 flex flex-wrap gap-2">
          <Button small variant="soft" disabled={busy} onClick={() => setEditing(true)}>
            {review.ownerReply ? t('o.editReply') : t('o.reply')}
          </Button>
          <Button small variant="ghost" disabled={busy} onClick={() => run(() => setReviewHidden(review.id, !review.hidden))}>
            {review.hidden ? t('o.showOnPage') : t('o.hideFromPage')}
          </Button>
        </div>
      )}
    </li>
  );
}

export default function ReviewsPage() {
  const loaded = useAsync(listReviews, 'owner-reviews');

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!loaded.data) return <Spinner />;
  const { average, visibleCount, hiddenCount, reviews } = loaded.data;

  return (
    <div className="mx-auto w-full max-w-3xl">
      {reviews.length === 0 ? (
        <EmptyState icon="star" title={t('o.noReviewsYet')}>
          {t('o.afterYouMarkAVisit')}
        </EmptyState>
      ) : (
        <>
          <div className="flex items-center gap-4 border-b border-hud-border px-4 py-4">
            <div className="font-display text-[36px] font-extrabold leading-none">{visibleCount > 0 ? average.toFixed(1) : '–'}</div>
            <div>
              <Stars rating={average} size={20} label={t('o.averageRatingValueOutOf', { value: average.toFixed(1) })} />
              <div className="mt-0.5 text-[12px] text-text-dimmed">
                {visibleCount}{' '}{t('o.onYourBookingPage')}{hiddenCount > 0 ? ` · ${hiddenCount} hidden` : ''}
              </div>
            </div>
          </div>
          <ul>
            {reviews.map((review) => (
              <ReviewRow key={review.id} review={review} onChanged={loaded.reload} />
            ))}
          </ul>
        </>
      )}
    </div>
  );
}
