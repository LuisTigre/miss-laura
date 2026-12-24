import { useState } from 'react';
import { serverTextOrNull } from '../../i18n/server';
import { Link, useParams } from 'react-router-dom';
import { getReviewInvitation, submitReview } from '../../api/public';
import type { PublicReview } from '../../api/types';
import ReviewCard from '../../components/public/ReviewCard';
import { usePublicBusiness } from '../../components/public/PublicLayout';
import Button from '../../components/ui/Button';
import EmptyState from '../../components/ui/EmptyState';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Spinner from '../../components/ui/Spinner';
import StarInput from '../../components/ui/StarInput';
import { inputClass, labelClass } from '../../components/ui/classes';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage, errorStatus } from '../../lib/errors';
import { formatDateLong } from '../../lib/time';
import { businessHome } from '../../lib/publicScope';
import { t } from '../../i18n';

const MAX_COMMENT = 1000;

/** Reached from the link in the review request email. No sign-in; the token in the link is the key. */
export default function ReviewPage() {
  const { token = '' } = useParams();
  const business = usePublicBusiness();
  const loaded = useAsync(async () => {
    try {
      return await getReviewInvitation(token);
    } catch (err) {
      if (errorStatus(err) === 404) return null;
      throw err;
    }
  }, `review:${token}`);
  const [rating, setRating] = useState(0);
  const [comment, setComment] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [done, setDone] = useState<PublicReview | null>(null);

  if (loaded.loading && loaded.data === undefined) return <Spinner />;
  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (loaded.data === null || loaded.data === undefined) {
    return (
      <EmptyState icon="link_off" title={t('public.review.notFoundTitle')}>
        {t('public.review.notFoundBody', { business: business.name })}
      </EmptyState>
    );
  }

  const invitation = loaded.data;
  const submitted = done ?? invitation.existing;

  if (submitted) {
    return (
      <div>
        <h2 className="mb-1 font-display text-[22px] font-extrabold">{done ? t('public.review.thanks') : t('public.review.already')}</h2>
        <p className="mb-4 text-[14px] text-text-dimmed">
          {done ? t('public.review.helps', { name: invitation.clientFirstName }) : t('public.review.whatYouWrote')}
        </p>
        <ReviewCard review={submitted} businessName={business.name} />
        <Link to={businessHome(business)} className="mt-5 block text-center text-[14px] font-bold text-brand">
          {t('public.backToBooking')}
        </Link>
      </div>
    );
  }

  if (!invitation.canReview) {
    return (
      <EmptyState icon="schedule" title={t('public.review.notYet')}>
        {serverTextOrNull(invitation.notReviewableReason) ?? t('public.review.cannot')}
      </EmptyState>
    );
  }

  const send = async () => {
    if (rating === 0) {
      setError(t('public.review.tapStar'));
      return;
    }
    setBusy(true);
    setError(null);
    try {
      setDone(await submitReview(token, rating, comment));
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div>
      <h2 className="mb-1 font-display text-[22px] font-extrabold">{t('public.review.howWas')}</h2>
      <p className="mb-5 text-[14px] text-text-dimmed">
        {t('public.review.intro', { service: invitation.serviceName, date: formatDateLong(invitation.startAt), name: invitation.clientFirstName })}
      </p>

      <div className="mb-5">
        <span className={labelClass}>{t('public.review.yourRating')}</span>
        <StarInput value={rating} onChange={setRating} disabled={busy} />
      </div>

      <label className="block">
        <span className={labelClass}>{t('public.review.tellMore')}</span>
        <textarea
          className={`${inputClass} min-h-[120px] resize-y`}
          maxLength={MAX_COMMENT}
          value={comment}
          disabled={busy}
          onChange={(e) => setComment(e.target.value)}
          placeholder={t('public.review.placeholder')}
        />
        <span className="mt-1 block text-right text-[12px] text-text-dimmed">
          {comment.length}/{MAX_COMMENT}
        </span>
      </label>

      <p className="mt-1 text-[12px] text-text-dimmed">{t('public.review.shown')}</p>

      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block className="mt-5" disabled={busy} onClick={send}>
        {busy ? t('public.review.sending') : t('public.review.send')}
      </Button>
    </div>
  );
}
