import { Link, Outlet, useLocation, useOutletContext } from 'react-router-dom';
import { businessHome, publicScopeKey } from '../../lib/publicScope';
import { getBusiness } from '../../api/public';
import type { PublicBusiness } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { useTheme } from '../../hooks/useTheme';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';

export interface PublicOutletContext {
  business: PublicBusiness;
}

// eslint-disable-next-line react-refresh/only-export-components
export function usePublicBusiness(): PublicBusiness {
  return useOutletContext<PublicOutletContext>().business;
}

/** Frame for the client-facing pages: business name on top, contact details at the bottom. No sign-in. */
export default function PublicLayout() {
  const { pathname } = useLocation();
  const { data: business, error, loading, reload } = useAsync(getBusiness, `business:${publicScopeKey(pathname)}`);
  const { theme, toggleTheme } = useTheme();

  return (
    <div className="flex min-h-dvh flex-col bg-main-bg text-text-main">
      <header className="border-b border-hud-border bg-card-bg pt-[env(safe-area-inset-top)]">
        <div className="mx-auto flex w-full max-w-xl items-center justify-between px-4 py-3.5">
          <Link to={business ? businessHome(business) : '/book'} className="min-w-0">
            <h1 className="truncate font-display text-xl font-extrabold tracking-tight text-brand">{business?.name ?? ''}</h1>
            <p className="text-[12px] text-text-dimmed">Book your appointment</p>
          </Link>
          <button
            type="button"
            onClick={toggleTheme}
            aria-label="Toggle theme"
            className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full text-text-dimmed transition-colors hover:bg-hover hover:text-text-main"
          >
            <span className="material-symbols-outlined text-[20px]">{theme === 'light' ? 'dark_mode' : 'light_mode'}</span>
          </button>
        </div>
      </header>

      <main className="mx-auto w-full max-w-xl flex-1 px-4 pb-10 pt-5">
        {loading && !business && <Spinner />}
        {error && <ErrorNotice message={error} onRetry={reload} />}
        {business && <Outlet context={{ business } satisfies PublicOutletContext} />}
      </main>

      {business && (business.contactPhone || business.instagramHandle) && (
        <footer className="border-t border-hud-border bg-card-bg px-4 py-4 pb-[max(env(safe-area-inset-bottom),16px)] text-center text-[13px] text-text-dimmed">
          <ContactLine business={business} />
        </footer>
      )}
    </div>
  );
}

export function ContactLine({ business }: { business: PublicBusiness }) {
  return (
    <div className="flex flex-wrap items-center justify-center gap-x-5 gap-y-1">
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
    </div>
  );
}
