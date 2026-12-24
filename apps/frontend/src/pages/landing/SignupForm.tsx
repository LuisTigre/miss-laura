import { useState, type FormEvent } from 'react';
import { sendSignup } from '../../api/signup';
import Button from '../../components/ui/Button';
import Field from '../../components/ui/Field';
import { inputClass } from '../../components/ui/classes';
import { errorMessage } from '../../lib/errors';
import { currentLang, t } from '../../i18n';

const BUSINESS_TYPES = ['braids', 'hair', 'nails', 'barber', 'beauty', 'lashes', 'massage', 'tattoo', 'physio', 'lessons', 'coaching', 'other'];

/** The request to join: the admin reads it and answers by email with the invitation. */
export default function SignupForm() {
  const [form, setForm] = useState({ name: '', businessName: '', businessType: '', email: '', phone: '', message: '', website: '' });
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [sent, setSent] = useState<string | null>(null);
  const set = (key: keyof typeof form) => (e: { target: { value: string } }) => setForm((f) => ({ ...f, [key]: e.target.value }));

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await sendSignup({ ...form, language: currentLang() });
      setSent(form.email.trim());
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  if (sent) {
    return (
      <div className="rounded-3xl border border-hud-border bg-card-bg p-8 text-center">
        <span className="mx-auto flex h-16 w-16 items-center justify-center rounded-full bg-success/15 text-success">
          <span className="material-symbols-outlined text-[36px]">mark_email_read</span>
        </span>
        <h3 className="mt-4 font-display text-2xl font-extrabold">{t('landing.form.sentTitle')}</h3>
        <p className="mx-auto mt-2 max-w-[420px] text-[15px] leading-relaxed text-text-dimmed">{t('landing.form.sentText', { email: sent })}</p>
      </div>
    );
  }

  return (
    <form onSubmit={submit} className="space-y-4 rounded-3xl border border-hud-border bg-card-bg p-6 md:p-8">
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('landing.form.name')}>
          <input className={inputClass} required maxLength={120} autoComplete="name" value={form.name} onChange={set('name')} />
        </Field>
        <Field label={t('landing.form.business')}>
          <input className={inputClass} required maxLength={160} autoComplete="organization" value={form.businessName} onChange={set('businessName')} />
        </Field>
      </div>
      <Field label={t('landing.form.type')}>
        <select className={inputClass} required value={form.businessType} onChange={set('businessType')}>
          <option value="" disabled>
            {t('landing.form.choose')}
          </option>
          {BUSINESS_TYPES.map((b) => (
            <option key={b} value={b}>
              {t(`landing.types.${b}`)}
            </option>
          ))}
        </select>
      </Field>
      <div className="grid gap-4 sm:grid-cols-2">
        <Field label={t('landing.form.email')}>
          <input className={inputClass} type="email" required maxLength={255} autoComplete="email" value={form.email} onChange={set('email')} />
        </Field>
        <Field label={t('landing.form.phone')}>
          <input className={inputClass} type="tel" maxLength={40} autoComplete="tel" value={form.phone} onChange={set('phone')} />
        </Field>
      </div>
      <Field label={t('landing.form.message')}>
        <textarea className={`${inputClass} min-h-[96px]`} maxLength={1000} value={form.message} onChange={set('message')} placeholder={t('landing.form.messageHint')} />
      </Field>
      {/* People never see this field; a form that fills it in is a bot. */}
      <input type="text" name="website" tabIndex={-1} autoComplete="off" value={form.website} onChange={set('website')} className="hidden" aria-hidden />
      <Button type="submit" block disabled={busy} className="h-12 text-[15px]">
        {busy ? t('landing.form.sending') : t('landing.form.send')}
      </Button>
      <p className="text-center text-[12px] text-text-dimmed">{t('landing.form.privacy')}</p>
      {error && <p className="text-center text-[13px] font-semibold text-danger">{error}</p>}
    </form>
  );
}
