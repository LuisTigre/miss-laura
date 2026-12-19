import { useState } from 'react';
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
      <EmptyState icon="link_off" title="We could not find this visit">
        The link may be incomplete. Please check the email you received or contact {business.name}.
      </EmptyState>
    );
  }

  const invitation = loaded.data;
  const submitted = done ?? invitation.existing;

  if (submitted) {
    return (
      <div>
        <h2 className="mb-1 font-display text-[22px] font-extrabold">{done ? 'Thank you!' : 'You already reviewed this visit'}</h2>
        <p className="mb-4 text-[14px] text-text-dimmed">
          {done ? `Your review helps others choose, ${invitation.clientFirstName}.` : 'Here is what you wrote.'}
        </p>
        <ReviewCard review={submitted} businessName={business.name} />
        <Link to={businessHome(business)} className="mt-5 block text-center text-[14px] font-bold text-brand">
          Back to booking
        </Link>
      </div>
    );
  }

  if (!invitation.canReview) {
    return (
      <EmptyState icon="schedule" title="Not yet">
        {invitation.notReviewableReason ?? 'This visit cannot be reviewed.'}
      </EmptyState>
    );
  }

  const send = async () => {
    if (rating === 0) {
      setError('Tap a star to rate your visit.');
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
      <h2 className="mb-1 font-display text-[22px] font-extrabold">How was your visit?</h2>
      <p className="mb-5 text-[14px] text-text-dimmed">
        {invitation.serviceName} on {formatDateLong(invitation.startAt)}. Thank you for coming, {invitation.clientFirstName}.
      </p>

      <div className="mb-5">
        <span className={labelClass}>Your rating</span>
        <StarInput value={rating} onChange={setRating} disabled={busy} />
      </div>

      <label className="block">
        <span className={labelClass}>Tell us more (optional)</span>
        <textarea
          className={`${inputClass} min-h-[120px] resize-y`}
          maxLength={MAX_COMMENT}
          value={comment}
          disabled={busy}
          onChange={(e) => setComment(e.target.value)}
          placeholder="What did you like? Anything to improve?"
        />
        <span className="mt-1 block text-right text-[12px] text-text-dimmed">
          {comment.length}/{MAX_COMMENT}
        </span>
      </label>

      <p className="mt-1 text-[12px] text-text-dimmed">Your first name and the service are shown with your review.</p>

      {error && (
        <p role="alert" className="mt-4 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block className="mt-5" disabled={busy} onClick={send}>
        {busy ? 'Sending…' : 'Send review'}
      </Button>
    </div>
  );
}
