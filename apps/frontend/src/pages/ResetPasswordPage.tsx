import { useEffect, useState, type FormEvent } from 'react';
import { useSearchParams } from 'react-router-dom';
import AuthCard from '../components/account/AuthCard';
import PasswordFields from '../components/account/PasswordFields';
import { passwordProblem } from '../lib/password';
import Button from '../components/ui/Button';
import { supabase } from '../lib/supabase';
import { adoptLanguage, t } from '../i18n';

/**
 * Where the "choose a new password" email leads. The one-time code is used only when she saves, so a mail scanner
 * opening the link cannot spend it.
 */
export default function ResetPasswordPage() {
  const [params] = useSearchParams();
  const code = params.get('code') ?? '';
  const [password, setPassword] = useState('');
  const [repeat, setRepeat] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [expired, setExpired] = useState(!code);

  useEffect(() => adoptLanguage(params.get('lang')), [params]);

  const save = async (e: FormEvent) => {
    e.preventDefault();
    const problem = passwordProblem(password, repeat);
    if (problem) {
      setError(problem);
      return;
    }
    setBusy(true);
    setError(null);
    const { error: codeError } = await supabase.auth.verifyOtp({ token_hash: code, type: 'recovery' });
    if (codeError) {
      setExpired(true);
      setBusy(false);
      return;
    }
    const { error: saveError } = await supabase.auth.updateUser({ password });
    if (saveError) {
      setError(saveError.message);
      setBusy(false);
      return;
    }
    window.location.assign('/');
  };

  if (expired) {
    return (
      <AuthCard icon="link_off">
        <h1 className="font-display text-2xl font-extrabold">{t('account.resetGoneTitle')}</h1>
        <p className="mt-2 text-[14px] leading-relaxed text-text-dimmed">{t('account.resetGone')}</p>
        <Button block className="mt-6" onClick={() => window.location.assign('/')}>
          {t('account.backToSignIn')}
        </Button>
      </AuthCard>
    );
  }

  return (
    <AuthCard icon="lock_reset">
      <h1 className="font-display text-2xl font-extrabold">{t('account.resetTitle')}</h1>
      <p className="mt-2 text-[14px] leading-relaxed text-text-dimmed">{t('account.resetIntro')}</p>
      <form onSubmit={save} className="mt-6 space-y-4">
        <PasswordFields password={password} repeat={repeat} onPassword={setPassword} onRepeat={setRepeat} />
        <Button type="submit" block disabled={busy}>
          {busy ? t('account.saving') : t('account.saveAndEnter')}
        </Button>
      </form>
      {error && <p className="mt-4 text-[13px] font-semibold text-danger">{error}</p>}
    </AuthCard>
  );
}
