import { useState } from 'react';
import { t } from '../../i18n';

const words = () => ['', t('stars.poor'), t('stars.fair'), t('stars.good'), t('stars.veryGood'), t('stars.excellent')];

/** Five big tappable stars. Works as a radio group for keyboards and screen readers. */
export default function StarInput({ value, onChange, disabled = false }: { value: number; onChange: (rating: number) => void; disabled?: boolean }) {
  const [hover, setHover] = useState(0);
  const shown = hover || value;
  return (
    <div>
      <div role="radiogroup" aria-label={t('public.review.yourRating')} className="flex items-center gap-1" onMouseLeave={() => setHover(0)}>
        {[1, 2, 3, 4, 5].map((n) => (
          <button
            key={n}
            type="button"
            role="radio"
            aria-checked={value === n}
            aria-label={t('stars.label', { count: n, word: words()[n] })}
            disabled={disabled}
            onClick={() => onChange(n)}
            onMouseEnter={() => setHover(n)}
            onKeyDown={(e) => {
              if (e.key === 'ArrowRight' || e.key === 'ArrowUp') onChange(Math.min(5, (value || 0) + 1));
              if (e.key === 'ArrowLeft' || e.key === 'ArrowDown') onChange(Math.max(1, (value || 2) - 1));
            }}
            className="flex h-12 w-12 items-center justify-center rounded-xl transition-transform active:scale-90 focus-visible:outline focus-visible:outline-2 focus-visible:outline-brand disabled:opacity-50"
          >
            <span
              aria-hidden
              className={`material-symbols-outlined leading-none ${n <= shown ? 'text-warning' : 'text-text-dimmed/40'}`}
              style={{ fontSize: 38, fontVariationSettings: `'FILL' ${n <= shown ? 1 : 0}, 'wght' 400, 'GRAD' 0, 'opsz' 24` }}
            >
              star
            </span>
          </button>
        ))}
      </div>
      <div className="mt-1 h-5 text-[13px] font-semibold text-text-dimmed" aria-live="polite">
        {shown ? words()[shown] : t('stars.tap')}
      </div>
    </div>
  );
}
