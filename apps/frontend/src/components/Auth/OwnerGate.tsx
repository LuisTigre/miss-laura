import type { ReactNode } from 'react';
import { getMe, getSettings } from '../../api/owner';
import { setBusinessTimeZone } from '../../lib/time';
import { useAuth } from '../../contexts/AuthContext';
import { useAsync } from '../../hooks/useAsync';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';
import { MeContext } from '../../contexts/MeContext';
import { t } from '../../i18n';

/** The panel is for the owner of a business only. Any other signed-in account gets a friendly stop screen. */
export default function OwnerGate({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const me = useAsync(getMe, `me:${user?.id ?? ''}`);
  // Times in the panel are the business's; wait for its zone so nothing shows in the wrong one. An account that runs
  // no business gets an error here, and only needs the stop screen below.
  const settings = useAsync(getSettings, `owner-zone:${user?.id ?? ''}`);
  if (settings.data) setBusinessTimeZone(settings.data.timeZone);

  if ((me.loading && !me.data) || (me.data?.owner && settings.loading && !settings.data)) {
    return (
      <div className="flex min-h-dvh items-center justify-center bg-main-bg">
        <Spinner />
      </div>
    );
  }
  if (me.error) {
    return (
      <div className="min-h-dvh bg-main-bg pt-10 text-text-main">
        <ErrorNotice message={me.error} onRetry={me.reload} />
      </div>
    );
  }
  if (!me.data?.owner) {
    return (
      <div className="flex min-h-dvh items-center justify-center bg-main-bg px-6 text-text-main">
        <div className="w-full max-w-sm rounded-2xl border border-hud-border bg-card-bg p-6 text-center">
          <span className="material-symbols-outlined text-[40px] text-brand">lock</span>
          <h1 className="mt-2 font-display text-xl font-extrabold">{t('o.thisIsTheOwnersPanel')}</h1>
          <p className="mt-2 text-[14px] text-text-dimmed">
            {t('o.youAreSignedInAs')}{' '}{user?.email}{t('o.whichDoesNotRunA')}{' '}<a className="font-semibold text-brand" href="/book">/book</a>.
          </p>
          {me.data?.admin && (
            <a href="/admin" className="mt-4 inline-block text-[14px] font-bold text-brand">
              {t('o.goToThePlatformAdmin')}
            </a>
          )}
          <Button variant="soft" block className="mt-5" onClick={logout}>
            {t('o.signOut')}
          </Button>
        </div>
      </div>
    );
  }
  return <MeContext.Provider value={me.data}>{children}</MeContext.Provider>;
}
