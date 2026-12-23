import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import PasswordFields from '../account/PasswordFields';
import { passwordProblem } from '../../lib/password';
import Button from '../ui/Button';
import SectionLabel from '../ui/SectionLabel';
import { useAuth } from '../../contexts/AuthContext';
import { supabase } from '../../lib/supabase';
import { t } from '../../i18n';

/** The owner's own sign-in: her email, a new password, and the tour of the app. */
export default function AccountPanel() {
  const { user } = useAuth();
  const [password, setPassword] = useState('');
  const [repeat, setRepeat] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);
  const google = user?.app_metadata?.provider === 'google' && !(user?.app_metadata?.providers ?? []).includes('email');

  const save = async (e: FormEvent) => {
    e.preventDefault();
    setSaved(false);
    const problem = passwordProblem(password, repeat);
    if (problem) {
      setError(problem);
      return;
    }
    setBusy(true);
    setError(null);
    const { error: saveError } = await supabase.auth.updateUser({ password });
    setBusy(false);
    if (saveError) {
      setError(saveError.message);
      return;
    }
    setPassword('');
    setRepeat('');
    setSaved(true);
  };

  return (
    <div className="mx-auto mt-4 max-w-[640px] space-y-6">
      <section className="rounded-2xl border border-hud-border bg-card-bg p-5">
        <SectionLabel>{t('account.signIn')}</SectionLabel>
        <p className="mt-2 text-[14px]">
          {t('account.signedInWith')} <span className="font-semibold">{user?.email}</span>
        </p>
        {google && <p className="mt-1 text-[13px] text-text-dimmed">{t('account.googleNote')}</p>}
      </section>

      <form onSubmit={save} className="space-y-4 rounded-2xl border border-hud-border bg-card-bg p-5">
        <SectionLabel>{google ? t('account.addPassword') : t('account.changePassword')}</SectionLabel>
        <PasswordFields password={password} repeat={repeat} onPassword={(v) => { setPassword(v); setSaved(false); }} onRepeat={setRepeat} />
        <Button type="submit" disabled={busy || !password}>
          {busy ? t('account.saving') : t('account.savePassword')}
        </Button>
        {saved && <p className="text-[13px] font-semibold text-emerald-500">{t('account.passwordSaved')}</p>}
        {error && <p className="text-[13px] font-semibold text-danger">{error}</p>}
      </form>

      <section className="flex items-center justify-between gap-4 rounded-2xl border border-hud-border bg-card-bg p-5">
        <div>
          <SectionLabel>{t('account.tourTitle')}</SectionLabel>
          <p className="mt-1 text-[13px] text-text-dimmed">{t('account.tourHint')}</p>
        </div>
        <Link to="/welcome" className="shrink-0 rounded-xl bg-hover px-4 py-2.5 text-[14px] font-bold hover:bg-hud-border">
          {t('account.openTour')}
        </Link>
      </section>
    </div>
  );
}
