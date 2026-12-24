import { useState, type FormEvent } from 'react';
import { bookAppointment, getPaymentConfig } from '../../api/public';
import type { PaymentMode, PublicAppointment, PublicLinkPage, PublicService, SurveyAnswers } from '../../api/types';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import { inputClass } from '../ui/classes';
import SurveyForm from './SurveyForm';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage, errorStatus } from '../../lib/errors';
import { centsFromInput, formatMoney } from '../../lib/money';
import { firstMissing, visibleAnswers } from '../../lib/survey';
import { formatDateLong, formatTime } from '../../lib/time';
import { t } from '../../i18n';

interface BookingFormProps {
  link: PublicLinkPage;
  /** Null for a time-only booking. */
  service: PublicService | null;
  /** The survey answers given so far (a survey before the time is answered on its own step). */
  answers: SurveyAnswers;
  onAnswers: (next: SurveyAnswers) => void;
  startAt: string;
  /** The staff member she chose; undefined for anyone free. */
  staffId?: string;
  onClose: () => void;
  onBooked: (booking: PublicAppointment) => void;
  /** The chosen time was taken in the meantime (409). */
  onTaken: (message: string) => void;
}

/** Last step: name and contact details for the chosen time. */
export default function BookingForm({ link, service, answers, onAnswers, startAt, staffId, onClose, onBooked, onTaken }: BookingFormProps) {
  const { prefill } = link;
  const fallbackTitle = link.name;
  const [fullName, setFullName] = useState(prefill?.fullName ?? '');
  const [phone, setPhone] = useState(prefill?.phone ?? '');
  const [email, setEmail] = useState(prefill?.email ?? '');
  const [notes, setNotes] = useState('');
  const [website, setWebsite] = useState('');
  const [agreed, setAgreed] = useState('');
  const [marketing, setMarketing] = useState(false);
  const [mode, setMode] = useState<PaymentMode | null>(link.paymentModes.length === 1 ? link.paymentModes[0] : null);
  const surveyHere = link.survey !== null && link.survey.position === 'AFTER_TIME';
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const payments = useAsync(getPaymentConfig, 'payment-config');
  const online = payments.data?.onlinePayments === true;
  const deposit = service?.depositCents ?? 0;
  const hasDeposit = deposit > 0;
  const manual = mode === 'MANUAL';
  const payOnline = hasDeposit && online && mode === 'ONLINE';

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (!fullName.trim()) return setError(t('public.form.errName'));
    if (!phone.trim() && !email.trim()) return setError(t('public.form.errContact'));
    if (link.askAgreedPrice && !(centsFromInput(agreed) > 0)) return setError(t('public.form.errAgreed'));
    if (link.survey) {
      const missing = firstMissing(link.survey.questions, answers);
      if (missing) return setError(t('public.link.pleaseAnswer', { label: missing.label }));
    }
    if (link.paymentModes.length > 1 && !mode) return setError(t('public.form.errPayment'));
    setBusy(true);
    setError(null);
    try {
      const booking = await bookAppointment({
        linkSlug: link.slug,
        serviceId: service?.id,
        startAt,
        fullName: fullName.trim(),
        phone: phone.trim(),
        email: email.trim(),
        notes: notes.trim(),
        website,
        ...(link.askAgreedPrice ? { agreedPriceCents: centsFromInput(agreed) } : {}),
        ...(link.survey ? { answers: visibleAnswers(link.survey.questions, answers) } : {}),
        ...(mode ? { paymentMode: mode } : {}),
        ...(marketing ? { marketingConsent: true } : {}),
        ...(staffId ? { staffId } : {}),
      });
      if (booking.paymentUrl) {
        window.location.assign(booking.paymentUrl);
        return;
      }
      onBooked(booking);
    } catch (err) {
      if (errorStatus(err) === 409) {
        onTaken(errorMessage(err));
      } else {
        setError(errorMessage(err));
        setBusy(false);
      }
    }
  };

  return (
    <StackSheet title={t('public.form.title')} subtitle={`${service?.name ?? fallbackTitle} · ${formatDateLong(startAt)}, ${formatTime(startAt)}`} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4 px-4 pt-4" noValidate>
        <Field label={t('public.form.fullName')}>
          <input className={inputClass} value={fullName} onChange={(e) => setFullName(e.target.value)} autoComplete="name" autoFocus required />
        </Field>
        <Field label={t('public.form.phone')}>
          <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => setPhone(e.target.value)} autoComplete="tel" placeholder="+48 600 100 200" />
        </Field>
        <Field label={t('public.form.email')} hint={t('public.form.emailHint')}>
          <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" />
        </Field>
        <Field label={t('public.form.notes')} hint={t('public.form.notesHint')}>
          <textarea className={`${inputClass} min-h-24 resize-none`} value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={1000} />
        </Field>

        {link.askAgreedPrice && (
          <Field label={t('public.form.agreedPrice')} hint={t('public.form.agreedPriceHint')}>
            <div className="relative">
              <input
                className={`${inputClass} pr-14`}
                inputMode="decimal"
                value={agreed}
                onChange={(e) => setAgreed(e.target.value)}
                placeholder="0"
                aria-required
              />
              <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[14px] text-text-dimmed">{service?.currency ?? 'PLN'}</span>
            </div>
          </Field>
        )}

        {surveyHere && link.survey && (
          <section aria-label={t('public.form.aFewQuestions')} className="space-y-3 rounded-2xl border border-hud-border bg-card-bg p-4">
            <h3 className="text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.form.aFewQuestions')}</h3>
            <SurveyForm survey={link.survey} answers={answers} onChange={onAnswers} />
          </section>
        )}

        {/* Honeypot: invisible to people, tempting to bots. */}
        <div aria-hidden className="absolute -left-[9999px] h-0 w-0 overflow-hidden">
          <label>
            Website
            <input tabIndex={-1} autoComplete="off" value={website} onChange={(e) => setWebsite(e.target.value)} />
          </label>
        </div>

        {link.paymentModes.length > 1 && (
          <fieldset className="space-y-2">
            <legend className="mb-1.5 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">{t('public.form.howPay')}</legend>
            {(['ONLINE', 'MANUAL'] as PaymentMode[]).filter((m) => link.paymentModes.includes(m)).map((m) => (
              <label
                key={m}
                className={`flex cursor-pointer items-center gap-2.5 rounded-xl border px-3.5 py-2.5 text-[15px] transition-colors ${
                  mode === m ? 'border-brand bg-brand/10 font-semibold' : 'border-hud-border bg-sunken hover:border-brand/60'
                }`}
              >
                <input type="radio" name="payment-mode" className="h-4 w-4 accent-brand" checked={mode === m} onChange={() => setMode(m)} />
                {m === 'ONLINE' ? t('public.form.payOnline') : t('public.form.payManual')}
              </label>
            ))}
          </fieldset>
        )}
        {manual && link.manualPaymentInstructions && (
          <div className="flex items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]">
            <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">account_balance</span>
            <p>
              <span className="font-semibold">{t('public.form.howToPay')}</span>
              <span className="mt-0.5 block whitespace-pre-line text-text-dimmed">{link.manualPaymentInstructions}</span>
            </p>
          </div>
        )}

        {hasDeposit && (
          <div className="flex items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]">
            <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">verified_user</span>
            <p>
              <span className="font-semibold">{t('public.form.depositHolds', { amount: formatMoney(deposit, service?.currency ?? 'PLN') })}</span>{' '}
              <span className="text-text-dimmed">
                {manual
                  ? t('public.form.depositManual')
                  : online
                    ? t('public.form.depositOnline')
                    : t('public.form.depositContact')}
              </span>
            </p>
          </div>
        )}

        <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[14px]">
          <input type="checkbox" className="mt-0.5 h-4 w-4 shrink-0 accent-brand" checked={marketing} onChange={(e) => setMarketing(e.target.checked)} />
          <span>
            <span className="font-semibold">{t('public.form.marketing')}</span>
            <span className="mt-0.5 block text-[12px] text-text-dimmed">{t('public.form.marketingHint')}</span>
          </span>
        </label>

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button type="submit" block disabled={busy}>
          {busy ? (payOnline ? t('public.form.openingPayment') : t('public.form.booking')) : payOnline ? t('public.form.continuePayment') : t('public.form.confirm')}
        </Button>
      </form>
    </StackSheet>
  );
}
