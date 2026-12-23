import { useEffect } from 'react';
import { Link, Outlet, useLocation, useOutletContext } from 'react-router-dom';
import { applyBrand } from '../../lib/brand';
import { setBusinessTimeZone } from '../../lib/time';
import { businessHome, publicScopeKey } from '../../lib/publicScope';
import { isDemoPath } from '../../lib/demo';
import { getBusiness } from '../../api/public';
import type { PublicBusiness } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { useTheme } from '../../hooks/useTheme';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import LanguageSwitcher from '../ui/LanguageSwitcher';
import { t } from '../../i18n';

export interface PublicOutletContext {
  business: PublicBusiness;
}

// eslint-disable-next-line react-refresh/only-export-components
export function usePublicBusiness(): PublicBusiness {
  return useOutletContext<PublicOutletContext>().business;
}

/** Frame for the client-facing pages: the business's cover, logo and name on top, contact details at the bottom. No sign-in. */
export default function PublicLayout() {
  const { pathname } = useLocation();
  const { data: business, error, loading, reload } = useAsync(getBusiness, `business:${publicScopeKey(pathname)}`);
  const { theme, toggleTheme } = useTheme();
  // Times on these pages are the business's; set before the pages below render them.
  if (business) setBusinessTimeZone(business.timeZone);

  const brandColor = business?.brandColor ?? null;
  useEffect(() => {
    applyBrand(brandColor);
    return () => applyBrand(null);
  }, [brandColor]);

  const hasContact = !!business && !!(business.contactPhone || business.instagramHandle || business.whatsapp || business.address);

  return (
    <div className="flex min-h-dvh flex-col bg-main-bg text-text-main">
      {isDemoPath(pathname) && (
        <div className="flex items-center justify-center gap-3 bg-text-main px-4 py-2 text-center text-[13px] font-semibold text-main-bg">
          <span>{t('demo.banner')}</span>
          <Link to="/#demos" className="shrink-0 underline">
            {t('demo.back')}
          </Link>
        </div>
      )}
      <header className="border-b border-hud-border bg-card-bg pt-[env(safe-area-inset-top)]">
        {business?.coverUrl && (
          <div className="mx-auto w-full max-w-xl">
            <img src={business.coverUrl} alt="" className="aspect-[3/1] w-full object-cover sm:rounded-b-2xl" />
          </div>
        )}
        <div className="mx-auto flex w-full max-w-xl items-center justify-between gap-3 px-4 py-3.5">
          <Link to={business ? businessHome(business) : '/book'} className="flex min-w-0 items-center gap-3">
            {business?.logoUrl && (
              <img src={business.logoUrl} alt="" className="h-12 w-12 shrink-0 rounded-xl border border-hud-border bg-card-bg object-cover" />
            )}
            <span className="min-w-0">
              <h1 className="truncate font-display text-xl font-extrabold tracking-tight text-brand">{business?.name ?? ''}</h1>
              <p className="text-[12px] text-text-dimmed">{t('public.bookYourAppointment')}</p>
            </span>
          </Link>
          <span className="flex shrink-0 items-center">
          <LanguageSwitcher />
          <button
            type="button"
            onClick={toggleTheme}
            aria-label={t('common.toggleTheme')}
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-text-dimmed transition-colors hover:bg-hover hover:text-text-main"
          >
            <span className="material-symbols-outlined text-[20px]">{theme === 'light' ? 'dark_mode' : 'light_mode'}</span>
          </button>
          </span>
        </div>
      </header>

      <main className="mx-auto w-full max-w-xl flex-1 px-4 pb-10 pt-5">
        {loading && !business && <Spinner />}
        {error && <ErrorNotice message={error} onRetry={reload} />}
        {business && <Outlet context={{ business } satisfies PublicOutletContext} />}
      </main>

      {business && hasContact && (
        <footer className="border-t border-hud-border bg-card-bg px-4 py-4 pb-[max(env(safe-area-inset-bottom),16px)] text-center text-[13px] text-text-dimmed">
          <ContactLine business={business} />
        </footer>
      )}
    </div>
  );
}

/** "+48 600 000 000" -> "48600000000", as wa.me wants it. */
function whatsappLink(number: string): string {
  return `https://wa.me/${number.replace(/\D/g, '')}`;
}

// eslint-disable-next-line react-refresh/only-export-components
export function mapLink(address: string): string {
  return `https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(address)}`;
}

export function ContactLine({ business }: { business: PublicBusiness }) {
  return (
    <div className="flex flex-wrap items-center justify-center gap-x-5 gap-y-1">
      {business.whatsapp && (
        <a href={whatsappLink(business.whatsapp)} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1.5 font-semibold text-brand hover:opacity-80">
          <span className="material-symbols-outlined text-[16px]">chat</span>
          {t('public.messageOnWhatsapp')}
        </a>
      )}
      {business.contactPhone && (
        <a href={`tel:${business.contactPhone.replace(/\s/g, '')}`} className="inline-flex items-center gap-1.5 hover:text-text-main">
          <span className="material-symbols-outlined text-[16px]">call</span>
          {business.contactPhone}
        </a>
      )}
      {business.instagramHandle && (
        <a
          href={`https://instagram.com/${business.instagramHandle.replace(/^@/, '')}`}
          target="_blank"
          rel="noreferrer"
          className="inline-flex items-center gap-1.5 hover:text-text-main"
        >
          <span className="material-symbols-outlined text-[16px]">photo_camera</span>@{business.instagramHandle.replace(/^@/, '')}
        </a>
      )}
      {business.address && (
        <a href={mapLink(business.address)} target="_blank" rel="noreferrer" className="inline-flex items-center gap-1.5 hover:text-text-main">
          <span className="material-symbols-outlined text-[16px]">location_on</span>
          {business.address}
        </a>
      )}
    </div>
  );
}
