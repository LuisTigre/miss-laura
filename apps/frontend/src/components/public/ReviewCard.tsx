import type { PublicReview } from '../../api/types';
import Stars from '../ui/Stars';
import { formatIn } from '../../lib/time';

/** One review with the owner's reply under it. */
export default function ReviewCard({ review, businessName }: { review: PublicReview; businessName: string }) {
  return (
    <article className="rounded-2xl border border-hud-border bg-card-bg p-4">
      <div className="flex items-center justify-between gap-3">
        <Stars rating={review.rating} size={18} />
        <time dateTime={review.createdAt} className="text-[12px] text-text-dimmed">
          {formatIn(review.createdAt, 'd MMM yyyy')}
        </time>
      </div>
      {review.comment && <p className="mt-2 whitespace-pre-line text-[14px] leading-relaxed">{review.comment}</p>}
      <div className="mt-2 text-[12px] font-semibold text-text-dimmed">
        {review.authorName} <span className="font-normal">· {review.serviceName}</span>
      </div>
      {review.ownerReply && (
        <div className="mt-3 rounded-xl bg-brand/10 px-3.5 py-2.5">
          <div className="text-[11px] font-extrabold uppercase tracking-[1.5px] text-brand">Reply from {businessName}</div>
          <p className="mt-1 whitespace-pre-line text-[13px] leading-relaxed">{review.ownerReply}</p>
        </div>
      )}
    </article>
  );
}
