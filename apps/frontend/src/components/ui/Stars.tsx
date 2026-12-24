import { t } from '../../i18n';
/** Read-only star rating. A fractional average rounds to the nearest half star. */
export default function Stars({ rating, size = 18, label }: { rating: number; size?: number; label?: string }) {
  const rounded = Math.round(rating * 2) / 2;
  return (
    <span role="img" aria-label={label ?? t('stars.outOf5', { rating })} className="inline-flex items-center">
      {[1, 2, 3, 4, 5].map((n) => {
        const icon = rounded >= n ? 'star' : rounded >= n - 0.5 ? 'star_half' : 'star';
        const filled = rounded >= n - 0.5;
        return (
          <span
            key={n}
            aria-hidden
            className={`material-symbols-outlined leading-none ${filled ? 'text-warning' : 'text-text-dimmed/40'}`}
            style={{ fontSize: size, fontVariationSettings: `'FILL' ${filled ? 1 : 0}, 'wght' 400, 'GRAD' 0, 'opsz' 24` }}
          >
            {icon}
          </span>
        );
      })}
    </span>
  );
}
