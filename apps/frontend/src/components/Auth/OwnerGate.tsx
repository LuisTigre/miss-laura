import type { ReactNode } from 'react';
import { getMe } from '../../api/owner';
import { useAuth } from '../../contexts/AuthContext';
import { useAsync } from '../../hooks/useAsync';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Spinner from '../ui/Spinner';

/** The panel is for the owner only. Any other signed-in account gets a friendly stop screen. */
export default function OwnerGate({ children }: { children: ReactNode }) {
  const { user, logout } = useAuth();
  const me = useAsync(getMe, `me:${user?.id ?? ''}`);

  if (me.loading && !me.data) {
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
          <h1 className="mt-2 font-display text-xl font-extrabold">This is the owner's panel</h1>
          <p className="mt-2 text-[14px] text-text-dimmed">
            You are signed in as {user?.email}, which is not the owner account. Clients can book at <a className="font-semibold text-brand" href="/book">/book</a>.
          </p>
          <Button variant="soft" block className="mt-5" onClick={logout}>
            Sign out
          </Button>
        </div>
      </div>
    );
  }
  return <>{children}</>;
}
