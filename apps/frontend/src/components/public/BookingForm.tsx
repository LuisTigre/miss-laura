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
    if (!fullName.trim()) return setError('Please enter your name.');
    if (!phone.trim() && !email.trim()) return setError('Please leave a phone number or an email address.');
    if (link.askAgreedPrice && !(centsFromInput(agreed) > 0)) return setError('Please enter the agreed price.');
    if (link.survey) {
      const missing = firstMissing(link.survey.questions, answers);
      if (missing) return setError(`Please answer: ${missing.label}`);
    }
    if (link.paymentModes.length > 1 && !mode) return setError('Please choose how you will pay.');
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
    <StackSheet title="Your details" subtitle={`${service?.name ?? fallbackTitle} · ${formatDateLong(startAt)}, ${formatTime(startAt)}`} onClose={onClose}>
      <form onSubmit={submit} className="space-y-4 px-4 pt-4" noValidate>
        <Field label="Full name">
          <input className={inputClass} value={fullName} onChange={(e) => setFullName(e.target.value)} autoComplete="name" autoFocus required />
        </Field>
        <Field label="Phone">
          <input className={inputClass} type="tel" inputMode="tel" value={phone} onChange={(e) => setPhone(e.target.value)} autoComplete="tel" placeholder="+48 600 100 200" />
        </Field>
        <Field label="Email" hint="Phone or email is enough, both is best.">
          <input className={inputClass} type="email" inputMode="email" value={email} onChange={(e) => setEmail(e.target.value)} autoComplete="email" />
        </Field>
        <Field label="Notes (optional)" hint="Hair length, the style you have in mind, anything I should know.">
          <textarea className={`${inputClass} min-h-24 resize-none`} value={notes} onChange={(e) => setNotes(e.target.value)} maxLength={1000} />
        </Field>

        {link.askAgreedPrice && (
          <Field label="Agreed price" hint="The price we agreed on.">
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
          <section aria-label="A few questions" className="space-y-3 rounded-2xl border border-hud-border bg-card-bg p-4">
            <h3 className="text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">A few questions</h3>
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
            <legend className="mb-1.5 text-[10px] font-extrabold uppercase tracking-[2px] text-text-dimmed">How will you pay?</legend>
            {(['ONLINE', 'MANUAL'] as PaymentMode[]).filter((m) => link.paymentModes.includes(m)).map((m) => (
              <label
                key={m}
                className={`flex cursor-pointer items-center gap-2.5 rounded-xl border px-3.5 py-2.5 text-[15px] transition-colors ${
                  mode === m ? 'border-brand bg-brand/10 font-semibold' : 'border-hud-border bg-sunken hover:border-brand/60'
                }`}
              >
                <input type="radio" name="payment-mode" className="h-4 w-4 accent-brand" checked={mode === m} onChange={() => setMode(m)} />
                {m === 'ONLINE' ? 'Online, by card' : 'Cash or bank transfer'}
              </label>
            ))}
          </fieldset>
        )}
        {manual && link.manualPaymentInstructions && (
          <div className="flex items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]">
            <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">account_balance</span>
            <p>
              <span className="font-semibold">How to pay</span>
              <span className="mt-0.5 block whitespace-pre-line text-text-dimmed">{link.manualPaymentInstructions}</span>
            </p>
          </div>
        )}

        {hasDeposit && (
          <div className="flex items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]">
            <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">verified_user</span>
            <p>
              <span className="font-semibold">A deposit of {formatMoney(deposit, service?.currency ?? 'PLN')} holds your time.</span>{' '}
              <span className="text-text-dimmed">
                {manual
                  ? 'You pay it by cash or bank transfer. The rest is paid at your visit.'
                  : online
                    ? 'Next you will pay it securely online. The rest is paid at your visit.'
                    : 'You will be contacted about paying it. The rest is paid at your visit.'}
              </span>
            </p>
          </div>
        )}

        <label className="flex cursor-pointer items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[14px]">
          <input type="checkbox" className="mt-0.5 h-4 w-4 shrink-0 accent-brand" checked={marketing} onChange={(e) => setMarketing(e.target.checked)} />
          <span>
            <span className="font-semibold">I'd like to hear about offers and news</span>
            <span className="mt-0.5 block text-[12px] text-text-dimmed">Optional. It does not affect your booking, and you can say no later.</span>
          </span>
        </label>

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button type="submit" block disabled={busy}>
          {busy ? (payOnline ? 'Opening payment…' : 'Booking…') : payOnline ? 'Continue to payment' : 'Confirm booking'}
        </Button>
      </form>
    </StackSheet>
  );
}
