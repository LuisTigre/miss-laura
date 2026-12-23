import { useRef, useState } from 'react';
import type { PublicService } from '../../api/types';
import { formatMoney } from '../../lib/money';
import { formatDuration } from '../../lib/time';
import Button from '../ui/Button';
import { t } from '../../i18n';

/** Length, price and deposit of a service, as the client sees them. */
export function ServiceFacts({ service }: { service: PublicService }) {
  return (
    <span className="mt-1.5 block text-[13px] font-semibold text-text-main">
      {formatDuration(service.durationMinutes)}
      {service.priceCents !== null && (
        <>
          {' '}
          <span className="text-text-dimmed">·</span> {formatMoney(service.priceCents, service.currency)}
        </>
      )}
      {service.depositCents !== null && service.depositCents > 0 && (
        <span className="font-normal text-text-dimmed"> · {t('common.deposit', { amount: formatMoney(service.depositCents, service.currency) })}</span>
      )}
    </span>
  );
}

/** The service's first photo, or a placeholder in the brand colour so the cards stay even. */
function CardPicture({ service }: { service: PublicService }) {
  const url = service.photoUrls[0];
  if (url) return <img src={url} alt="" loading="lazy" className="aspect-square w-full object-cover" />;
  return (
    <span className="flex aspect-square w-full items-center justify-center bg-gradient-to-br from-brand/25 to-brand/5" aria-hidden>
      <span className="material-symbols-outlined text-[40px] text-brand/70">spa</span>
    </span>
  );
}

/** An online-shop grid: one card per service, tap to open its detail. */
export function CatalogGrid({ services, onOpen }: { services: PublicService[]; onOpen: (s: PublicService) => void }) {
  return (
    <ul className="grid grid-cols-2 gap-3">
      {services.map((service) => (
        <li key={service.id}>
          <button
            type="button"
            onClick={() => onOpen(service)}
            className="flex h-full w-full flex-col overflow-hidden rounded-2xl border border-hud-border bg-card-bg text-left transition-colors hover:border-brand/60 active:bg-hover"
          >
            <CardPicture service={service} />
            <span className="flex flex-1 flex-col p-3">
              <span className="font-display text-[15px] font-bold leading-tight">{service.name}</span>
              {service.description && <span className="mt-1 line-clamp-2 text-[12px] text-text-dimmed">{service.description}</span>}
              <span className="mt-auto">
                <ServiceFacts service={service} />
              </span>
            </span>
          </button>
        </li>
      ))}
    </ul>
  );
}

/** Swipeable photos with dots; nothing when the service has none. */
function Gallery({ photos }: { photos: string[] }) {
  const strip = useRef<HTMLDivElement>(null);
  const [index, setIndex] = useState(0);
  if (!photos.length) return null;
  const go = (i: number) => strip.current?.scrollTo({ left: i * strip.current.clientWidth, behavior: 'smooth' });
  return (
    <div className="relative mb-4 overflow-hidden rounded-2xl border border-hud-border bg-sunken">
      <div
        ref={strip}
        className="flex snap-x snap-mandatory overflow-x-auto [scrollbar-width:none]"
        onScroll={(e) => setIndex(Math.round(e.currentTarget.scrollLeft / Math.max(1, e.currentTarget.clientWidth)))}
      >
        {photos.map((url, i) => (
          <img key={url} src={url} alt={t('public.catalog.photoOf', { n: i + 1, total: photos.length })} className="aspect-square w-full shrink-0 snap-center object-cover" />
        ))}
      </div>
      {photos.length > 1 && (
        <div className="absolute inset-x-0 bottom-2.5 flex justify-center gap-1.5">
          {photos.map((url, i) => (
            <button
              key={url}
              type="button"
              aria-label={t('public.catalog.showPhoto', { n: i + 1 })}
              onClick={() => go(i)}
              className={`h-2 rounded-full transition-all ${i === index ? 'w-5 bg-white' : 'w-2 bg-white/60'}`}
            />
          ))}
        </div>
      )}
    </div>
  );
}

/** One service like a product page: gallery, description, length and price, then book. */
export function ServiceDetail({ service, onBook, onBack }: { service: PublicService; onBook: () => void; onBack: () => void }) {
  return (
    <div>
      <button type="button" onClick={onBack} className="mb-3 inline-flex items-center gap-1 text-[14px] font-semibold text-text-dimmed hover:text-text-main">
        <span className="material-symbols-outlined text-[18px]">arrow_back</span>
        {t('public.catalog.allServices')}
      </button>
      <Gallery photos={service.photoUrls} />
      <h2 className="font-display text-[22px] font-extrabold leading-tight">{service.name}</h2>
      <ServiceFacts service={service} />
      {service.description && <p className="mt-3 whitespace-pre-line text-[15px] leading-relaxed text-text-dimmed">{service.description}</p>}
      <Button block className="mt-5" onClick={onBook}>
        {t('public.catalog.bookThis')}
      </Button>
    </div>
  );
}
