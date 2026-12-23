import { useState, type FormEvent, type ReactNode } from 'react';
import { useAuth } from '../../contexts/AuthContext';
import { supabaseConfigured } from '../../lib/supabase';
import { t } from '../../i18n';
import LanguageSwitcher from '../ui/LanguageSwitcher';

const inputClass =
  'w-full bg-main-bg/60 border border-hud-border rounded-xl px-4 py-3 text-text-main focus:outline-none focus:border-brand/60 transition-colors placeholder:text-text-dimmed';

/** Shows the owner sign-in screen until there is a Supabase session. There is no public sign-up. */
export default function ProtectedRoute({ children }: { children: ReactNode }) {
  const { isAuthenticated, loading, login, loginWithGoogle, sendPasswordReset } = useAuth();
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  if (loading) {
    return (
      <div className="flex min-h-dvh items-center justify-center bg-main-bg">
        <div className="h-12 w-12 animate-spin rounded-full border-4 border-brand/20 border-t-brand" />
      </div>
    );
  }

  if (isAuthenticated) return <>{children}</>;

  const handleLogin = async (e: FormEvent) => {
    e.preventDefault();
    setError(null);
    setNotice(null);
    setBusy(true);
    const { error: authError } = await login(email, password);
    setBusy(false);
    if (authError) {
      setError(authError.message.includes('Invalid login credentials') ? t('o.invalidEmailOrPassword') : authError.message);
    }
  };

  const handleReset = async () => {
    setError(null);
    if (!email) {
      setError(t('o.enterYourEmailFirst'));
      return;
    }
    const { error: authError } = await sendPasswordReset(email);
    if (authError) setError(authError.message);
    else setNotice(t('o.checkYourInboxForA'));
  };

  const handleGoogle = async () => {
    setError(null);
    const { error: authError } = await loginWithGoogle();
    if (authError) setError(authError.message);
  };

  return (
    <div className="relative flex min-h-dvh flex-col items-center justify-center bg-main-bg px-6 text-text-main">
      <div className="absolute right-4 top-4">
        <LanguageSwitcher />
      </div>
      <div className="w-full max-w-[400px] text-center">
        <div className="mx-auto mb-6 flex h-16 w-16 items-center justify-center rounded-2xl bg-brand/20">
          <span className="material-symbols-outlined text-[34px] text-brand">calendar_month</span>
        </div>
        <h1 className="font-display text-3xl font-extrabold tracking-tight">Miss Laura</h1>
        <p className="mt-2 mb-8 text-text-dimmed">{t('o.signInToManageYour')}</p>

        {!supabaseConfigured && (
          <div className="mb-4 rounded-xl border border-amber-500/30 bg-amber-500/10 p-3 text-sm text-amber-400">
            Supabase is not configured. Set VITE_SUPABASE_URL and VITE_SUPABASE_ANON_KEY in .env.local.
          </div>
        )}

        <div className="rounded-3xl border border-hud-border bg-card-bg p-6 text-left">
          <form onSubmit={handleLogin} className="space-y-4">
            <label className="block space-y-1.5">
              <span className="text-[11px] font-bold uppercase tracking-[2px] text-text-dimmed">Email</span>
              <input type="email" required value={email} onChange={(e) => setEmail(e.target.value)} className={inputClass} placeholder="name@example.com" />
            </label>
            <label className="block space-y-1.5">
              <span className="text-[11px] font-bold uppercase tracking-[2px] text-text-dimmed">{t('o.password')}</span>
              <input type="password" required value={password} onChange={(e) => setPassword(e.target.value)} className={inputClass} placeholder="••••••••" />
            </label>

            {error && <div className="rounded-xl border border-red-500/20 bg-red-500/10 p-3 text-sm font-semibold text-red-400">{error}</div>}
            {notice && <div className="rounded-xl border border-emerald-500/20 bg-emerald-500/10 p-3 text-sm font-semibold text-emerald-400">{notice}</div>}

            <button type="submit" disabled={busy} className="w-full rounded-xl bg-brand py-3 font-bold text-on-brand transition-opacity disabled:opacity-50">
              {busy ? t('o.signingIn') : t('o.signIn')}
            </button>
          </form>

          <div className="my-4 flex items-center gap-3">
            <div className="h-px flex-1 bg-hud-border" />
            <span className="text-[10px] font-bold uppercase tracking-[3px] text-text-dimmed">{t('account.or')}</span>
            <div className="h-px flex-1 bg-hud-border" />
          </div>

          <button onClick={handleGoogle} className="w-full rounded-xl border border-hud-border py-3 font-semibold hover:bg-hover">
            {t('o.continueWithGoogle')}
          </button>
          <button onClick={handleReset} className="mt-4 w-full text-xs font-semibold text-text-dimmed hover:text-text-main">
            {t('o.forgotYourPassword')}
          </button>
        </div>
      </div>
    </div>
  );
}
