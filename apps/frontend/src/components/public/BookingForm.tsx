import { useState, type FormEvent } from 'react';
import { bookAppointment, getPaymentConfig } from '../../api/public';
import type { Prefill, PublicAppointment, PublicService } from '../../api/types';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import { inputClass } from '../ui/classes';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage, errorStatus } from '../../lib/errors';
import { formatMoney } from '../../lib/money';
import { formatDateLong, formatTime } from '../../lib/time';

interface BookingFormProps {
  linkSlug: string;
  /** Null for a time-only booking. */
  service: PublicService | null;
  /** What the sheet names the visit, when there is no service. */
  fallbackTitle: string;
  prefill: Prefill | null;
  startAt: string;
  onClose: () => void;
  onBooked: (booking: PublicAppointment) => void;
  /** The chosen time was taken in the meantime (409). */
  onTaken: (message: string) => void;
}

/** Last step: name and contact details for the chosen time. */
export default function BookingForm({ linkSlug, service, fallbackTitle, prefill, startAt, onClose, onBooked, onTaken }: BookingFormProps) {
  const [fullName, setFullName] = useState(prefill?.fullName ?? '');
  const [phone, setPhone] = useState(prefill?.phone ?? '');
  const [email, setEmail] = useState(prefill?.email ?? '');
  const [notes, setNotes] = useState('');
  const [website, setWebsite] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const payments = useAsync(getPaymentConfig, 'payment-config');
  const online = payments.data?.onlinePayments === true;
  const deposit = service?.depositCents ?? 0;
  const hasDeposit = deposit > 0;

  const submit = async (e: FormEvent) => {
    e.preventDefault();
    if (busy) return;
    if (!fullName.trim()) return setError('Please enter your name.');
    if (!phone.trim() && !email.trim()) return setError('Please leave a phone number or an email address.');
    setBusy(true);
    setError(null);
    try {
      const booking = await bookAppointment({
        linkSlug,
        serviceId: service?.id,
        startAt,
        fullName: fullName.trim(),
        phone: phone.trim(),
        email: email.trim(),
        notes: notes.trim(),
        website,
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

        {/* Honeypot: invisible to people, tempting to bots. */}
        <div aria-hidden className="absolute -left-[9999px] h-0 w-0 overflow-hidden">
          <label>
            Website
            <input tabIndex={-1} autoComplete="off" value={website} onChange={(e) => setWebsite(e.target.value)} />
          </label>
        </div>

        {hasDeposit && (
          <div className="flex items-start gap-3 rounded-xl border border-hud-border bg-sunken px-3.5 py-3 text-[13px]">
            <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">verified_user</span>
            <p>
              <span className="font-semibold">A deposit of {formatMoney(deposit, service?.currency ?? 'PLN')} holds your time.</span>{' '}
              <span className="text-text-dimmed">
                {online
                  ? 'Next you will pay it securely online. The rest is paid at your visit.'
                  : 'You will be contacted about paying it. The rest is paid at your visit.'}
              </span>
            </p>
          </div>
        )}

        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button type="submit" block disabled={busy}>
          {busy ? (hasDeposit && online ? 'Opening payment…' : 'Booking…') : hasDeposit && online ? 'Continue to payment' : 'Confirm booking'}
        </Button>
      </form>
    </StackSheet>
  );
}
