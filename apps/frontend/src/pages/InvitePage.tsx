import { useEffect, useState, type FormEvent } from 'react';
import { useParams } from 'react-router-dom';
import { startWithPassword } from '../api/account';
import { acceptInvitation, getInvitation } from '../api/admin';
import AuthCard from '../components/account/AuthCard';
import PasswordFields from '../components/account/PasswordFields';
import { passwordProblem } from '../lib/password';
import Button from '../components/ui/Button';
import ErrorNotice from '../components/ui/ErrorNotice';
import Field from '../components/ui/Field';
import Spinner from '../components/ui/Spinner';
import { inputClass } from '../components/ui/classes';
import { useAuth } from '../contexts/AuthContext';
import { useAsync } from '../hooks/useAsync';
import { errorMessage, errorStatus } from '../lib/errors';
import { supabase } from '../lib/supabase';
import { adoptLanguage, t } from '../i18n';

/**
 * Where the welcome email leads. The invited person chooses her own password, which makes her account and opens her
 * panel. Someone who already has an account (or prefers Google) signs in with it and accepts instead.
 */
export default function InvitePage() {
  const { token = '' } = useParams();
  const { user, isAuthenticated, loading, logout, login } = useAuth();
  const invitation = useAsync(() => getInvitation(token), `invite:${token}`);
  const [password, setPassword] = useState('');
  const [repeat, setRepeat] = useState('');
  const [existing, setExisting] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const back = window.location.href;

  // The welcome email was written in her language; the page follows it unless she picked another here.
  useEffect(() => adoptLanguage(invitation.data?.language), [invitation.data?.language]);

  const invitedEmail = invitation.data?.email ?? '';

  const create = async (e: FormEvent) => {
    e.preventDefault();
    const problem = passwordProblem(password, repeat);
    if (problem) {
      setError(problem);
      return;
    }
    setBusy(true);
    setError(null);
    try {
      const { email } = await startWithPassword(token, password);
      const { error: signInError } = await login(email, password);
      if (signInError) throw signInError;
      window.location.assign('/welcome');
    } catch (err) {
      if (errorStatus(err) === 409) {
        setExisting(true);
        setPassword('');
        setRepeat('');
      } else {
        setError(errorMessage(err));
      }
      setBusy(false);
    }
  };

  const signIn = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    const { error: signInError } = await login(invitedEmail, password);
    setBusy(false);
    if (signInError) setError(t('o.invalidEmailOrPassword'));
  };

  const google = async () => {
    setError(null);
    const { error: authError } = await supabase.auth.signInWithOAuth({ provider: 'google', options: { redirectTo: back } });
    if (authError) setError(authError.message);
  };

  const accept = async () => {
    setBusy(true);
    setError(null);
    try {
      await acceptInvitation(token);
      window.location.assign('/welcome');
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  if ((invitation.loading && !invitation.data) || loading) {
    return (
      <AuthCard icon="mail">
        <Spinner />
      </AuthCard>
    );
  }
  if (invitation.error || !invitation.data) {
    return (
      <AuthCard icon="link_off">
        <h1 className="font-display text-2xl font-extrabold">{t('account.inviteGoneTitle')}</h1>
        <div className="mt-3">
          <ErrorNotice message={invitation.error ?? t('account.inviteGone')} />
        </div>
      </AuthCard>
    );
  }

  return (
    <AuthCard icon="waving_hand">
      <h1 className="font-display text-2xl font-extrabold">{t('account.welcomeTitle')}</h1>
      <p className="mt-2 text-[14px] leading-relaxed text-text-dimmed">
        {t('account.welcomeIntro', { business: invitation.data.businessName })}
      </p>

      {isAuthenticated ? (
        <div className="mt-6 space-y-3">
          <p className="text-[14px]">
            {t('o.signedInAs')} <span className="font-semibold">{user?.email}</span>.
          </p>
          <Button block disabled={busy} onClick={accept}>
            {busy ? t('o.accepting') : t('o.acceptAndOpenMyPanel')}
          </Button>
          <Button block variant="ghost" onClick={logout}>
            {t('o.useAnotherAccount')}
          </Button>
        </div>
      ) : existing ? (
        <form onSubmit={signIn} className="mt-6 space-y-4">
          <p className="rounded-xl bg-hover p-3 text-[13px] leading-relaxed">{t('account.alreadyHasAccount')}</p>
          <Field label={t('o.email')}>
            <input className={`${inputClass} opacity-70`} value={invitedEmail} readOnly />
          </Field>
          <Field label={t('o.password')}>
            <input className={inputClass} type="password" required autoComplete="current-password" value={password} onChange={(e) => setPassword(e.target.value)} />
          </Field>
          <Button type="submit" block disabled={busy}>
            {busy ? t('o.signingIn') : t('o.signIn')}
          </Button>
          <Button block variant="soft" onClick={google}>
            {t('o.continueWithGoogle')}
          </Button>
        </form>
      ) : (
        <form onSubmit={create} className="mt-6 space-y-4">
          <p className="text-[13px] leading-relaxed text-text-dimmed">{t('account.choosePasswordIntro')}</p>
          <Field label={t('account.yourAccount')}>
            <input className={`${inputClass} opacity-70`} value={invitedEmail} readOnly />
          </Field>
          <PasswordFields password={password} repeat={repeat} onPassword={setPassword} onRepeat={setRepeat} label={t('account.choosePassword')} />
          <Button type="submit" block disabled={busy}>
            {busy ? t('account.creating') : t('account.createAndEnter')}
          </Button>
          <div className="flex items-center gap-3">
            <div className="h-px flex-1 bg-hud-border" />
            <span className="text-[10px] font-bold uppercase tracking-[3px] text-text-dimmed">{t('account.or')}</span>
            <div className="h-px flex-1 bg-hud-border" />
          </div>
          <Button block variant="soft" onClick={google}>
            {t('o.continueWithGoogle')}
          </Button>
        </form>
      )}
      {error && <p className="mt-4 text-[13px] font-semibold text-danger">{error}</p>}
    </AuthCard>
  );
}
