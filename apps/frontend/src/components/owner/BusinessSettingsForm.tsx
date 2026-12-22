import { useEffect, useState } from 'react';
import { getProfile, getSettings, listServices, listSurveys, saveProfile, saveSettings } from '../../api/owner';
import type { BusinessProfile, ServiceSelection, Settings } from '../../api/types';
import { setBusinessTimeZone, timeZones } from '../../lib/time';
import BusinessProfileFields from './BusinessProfileFields';
import { PLACEHOLDERS, renderTemplate } from '../../lib/messageTemplate';
import { bookingIndexLink } from '../../lib/links';
import { MODES_LABEL, SELECTION_LABEL, modesChoice, modesFromChoice, type ModesChoice } from '../../lib/rules';
import Button from '../../components/ui/Button';
import CopyButton from '../../components/ui/CopyButton';
import ErrorNotice from '../../components/ui/ErrorNotice';
import Field from '../../components/ui/Field';
import SectionLabel from '../../components/ui/SectionLabel';
import Spinner from '../../components/ui/Spinner';
import Toggle from '../../components/ui/Toggle';
import { inputClass } from '../../components/ui/classes';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';

function NumberField({ label, hint, suffix, value, onChange }: { label: string; hint?: string; suffix: string; value: number; onChange: (n: number) => void }) {
  return (
    <Field label={label} hint={hint}>
      <div className="relative">
        <input
          className={`${inputClass} pr-20`}
          inputMode="numeric"
          value={Number.isFinite(value) ? String(value) : ''}
          onChange={(e) => onChange(e.target.value === '' ? NaN : Number(e.target.value.replace(/\D/g, '')))}
        />
        <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[13px] text-text-dimmed">{suffix}</span>
      </div>
    </Field>
  );
}

export default function BusinessSettingsForm() {
  const loaded = useAsync(getSettings, 'settings');
  const services = useAsync(async () => (await listServices()).filter((s) => s.active), 'services-active');
  const surveys = useAsync(listSurveys, 'owner-surveys');
  const loadedProfile = useAsync(getProfile, 'owner-profile');
  const [form, setForm] = useState<Settings | null>(null);
  const [saved, setSaved] = useState('');
  const [profile, setProfile] = useState<BusinessProfile | null>(null);
  const [savedProfile, setSavedProfile] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (loaded.data) {
      // Load the server's settings into the form once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setForm(loaded.data);
      setSaved(JSON.stringify(loaded.data));
    }
  }, [loaded.data]);

  useEffect(() => {
    if (loadedProfile.data) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setProfile(loadedProfile.data);
      setSavedProfile(JSON.stringify(loadedProfile.data));
    }
  }, [loadedProfile.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (loadedProfile.error) return <ErrorNotice message={loadedProfile.error} onRetry={loadedProfile.reload} />;
  if (!form || !profile) return <Spinner />;

  const set = <K extends keyof Settings>(key: K, value: Settings[K]) => setForm({ ...form, [key]: value });
  const settingsDirty = JSON.stringify(form) !== saved;
  const profileDirty = JSON.stringify(profile) !== savedProfile;
  const dirty = settingsDirty || profileDirty;
  const zoneChanged = !!loaded.data && form.timeZone !== loaded.data.timeZone;

  const save = async () => {
    if (!form.businessName.trim()) return setError('Please enter the business name.');
    const numbers = [form.slotIntervalMinutes, form.minNoticeMinutes, form.maxAdvanceDays, form.bufferMinutes, form.cancellationNoticeHours, form.timeOnlyDurationMinutes];
    if (numbers.some((n) => !Number.isFinite(n))) return setError('Please fill in all the booking rules.');
    setBusy(true);
    setError(null);
    try {
      if (profileDirty) {
        const savedP = await saveProfile({
          ...profile,
          whatsapp: profile.whatsapp?.trim() || null,
          address: profile.address?.trim() || null,
        });
        setProfile(savedP);
        setSavedProfile(JSON.stringify(savedP));
      }
      if (!settingsDirty) return;
      const result = await saveSettings({
        ...form,
        businessName: form.businessName.trim(),
        bookingIntro: form.bookingIntro?.trim() || null,
        manualPaymentInstructions: form.manualPaymentInstructions?.trim() || null,
        confirmationMessage: form.confirmationMessage?.trim() || null,
        welcomeMessage: form.welcomeMessage?.trim() || null,
        contactPhone: form.contactPhone?.trim() || null,
        instagramHandle: form.instagramHandle?.trim().replace(/^@/, '') || null,
      });
      setForm(result);
      setSaved(JSON.stringify(result));
      setBusinessTimeZone(result.timeZone);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="mx-auto w-full max-w-2xl space-y-6 px-4 py-4 pb-8">
      <section className="rounded-2xl border border-hud-border bg-card-bg p-4">
        <SectionLabel>Your booking page</SectionLabel>
        <p className="mt-1.5 text-[13px] text-text-dimmed">
          This page lists the links you marked as listed. Clients book without an account. Each group has its own links on the Groups screen.
        </p>
        <div className="mt-3 flex items-center gap-3">
          <code className="min-w-0 flex-1 truncate rounded-lg bg-sunken px-3 py-2 text-[13px]">{bookingIndexLink()}</code>
          <CopyButton text={bookingIndexLink()} label="Copy" />
        </div>
      </section>

      <section className="space-y-4">
        <SectionLabel>Business details</SectionLabel>
        <Field label="Business name">
          <input className={inputClass} value={form.businessName} onChange={(e) => set('businessName', e.target.value)} maxLength={120} />
        </Field>
        <Field label="Text on the booking page" hint="A short welcome shown above your services.">
          <textarea className={`${inputClass} min-h-24 resize-none`} value={form.bookingIntro ?? ''} onChange={(e) => set('bookingIntro', e.target.value)} />
        </Field>
        <div className="grid gap-4 sm:grid-cols-2">
          <Field label="Phone">
            <input className={inputClass} type="tel" inputMode="tel" value={form.contactPhone ?? ''} onChange={(e) => set('contactPhone', e.target.value)} />
          </Field>
          <Field label="Instagram">
            <input className={inputClass} value={form.instagramHandle ?? ''} onChange={(e) => set('instagramHandle', e.target.value)} placeholder="misslaura" />
          </Field>
        </div>
      </section>

      <BusinessProfileFields profile={profile} onChange={setProfile} />

      <section className="space-y-4">
        <SectionLabel>Defaults for every group</SectionLabel>
        <p className="-mt-2 text-[13px] text-text-dimmed">A group, a link or a client can change any of these for itself.</p>
        <Field label="What the client does">
          <select className={inputClass} value={form.serviceSelection} onChange={(e) => set('serviceSelection', e.target.value as ServiceSelection)}>
            {(Object.keys(SELECTION_LABEL) as ServiceSelection[]).map((key) => (
              <option key={key} value={key}>
                {SELECTION_LABEL[key]}
              </option>
            ))}
          </select>
        </Field>
        {form.serviceSelection === 'PRESET' && (
          <Field label="The service that is booked">
            <select className={inputClass} value={form.defaultServiceId ?? ''} onChange={(e) => set('defaultServiceId', e.target.value || null)}>
              <option value="">Choose a service</option>
              {(services.data ?? []).map((svc) => (
                <option key={svc.id} value={svc.id}>
                  {svc.name}
                </option>
              ))}
            </select>
          </Field>
        )}
        {form.serviceSelection === 'TIME_ONLY' && (
          <NumberField label="Length of the appointment" suffix="minutes" value={form.timeOnlyDurationMinutes} onChange={(n) => set('timeOnlyDurationMinutes', n)} hint="Used when clients only pick a time." />
        )}
        <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
          <div>
            <div className="text-[14px] font-semibold">Show prices to clients</div>
            <div className="text-[12px] text-text-dimmed">Off hides prices on the booking page and in the summary.</div>
          </div>
          <Toggle checked={form.showPrices} onChange={(v) => set('showPrices', v)} label="Show prices to clients" />
        </div>
      </section>

      <section className="space-y-4">
        <SectionLabel>Form, payments and emails</SectionLabel>
        <p className="-mt-2 text-[13px] text-text-dimmed">The same defaults: a group, a link or a client can change them.</p>
        <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
          <div>
            <div className="text-[14px] font-semibold">Ask for an agreed price</div>
            <div className="text-[12px] text-text-dimmed">Adds a required price field to the booking form. It becomes the total.</div>
          </div>
          <Toggle checked={form.askAgreedPrice} onChange={(v) => set('askAgreedPrice', v)} label="Ask for an agreed price" />
        </div>
        <Field label="Survey" hint="Questions every booking asks, unless a group, link or client says otherwise.">
          <select className={inputClass} value={form.surveyId ?? ''} onChange={(e) => set('surveyId', e.target.value || null)}>
            <option value="">No survey</option>
            {(surveys.data ?? []).map((sv) => (
              <option key={sv.id} value={sv.id}>
                {sv.name}
              </option>
            ))}
          </select>
        </Field>
        <Field label="How clients pay">
          <select
            className={inputClass}
            value={modesChoice(form.paymentModes) || 'ONLINE'}
            onChange={(e) => set('paymentModes', modesFromChoice(e.target.value as ModesChoice) ?? ['ONLINE'])}
          >
            {(Object.keys(MODES_LABEL) as ModesChoice[]).map((key) => (
              <option key={key} value={key}>
                {MODES_LABEL[key]}
              </option>
            ))}
          </select>
        </Field>
        {form.paymentModes.includes('MANUAL') && (
          <Field label="Payment instructions" hint="Shown on the confirmation page and in the email, for example your bank account number.">
            <textarea
              className={`${inputClass} min-h-24 resize-y`}
              value={form.manualPaymentInstructions ?? ''}
              placeholder="Transfer to PL00 0000 0000 0000, title: your name"
              onChange={(e) => set('manualPaymentInstructions', e.target.value)}
            />
          </Field>
        )}
        <p className="text-[12px] text-text-dimmed">Placeholders for the texts below: {PLACEHOLDERS.join(' ')}</p>
        <Field label="Confirmation message" hint="Replaces the opening sentence of the confirmation email. Empty uses the standard wording.">
          <textarea className={`${inputClass} min-h-20 resize-y`} value={form.confirmationMessage ?? ''} onChange={(e) => set('confirmationMessage', e.target.value)} />
        </Field>
        {form.confirmationMessage?.trim() && (
          <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px]">{renderTemplate(form.confirmationMessage)}</p>
        )}
        <Field label="Welcome message" hint="An extra paragraph in the confirmation of a client's first booking.">
          <textarea className={`${inputClass} min-h-20 resize-y`} value={form.welcomeMessage ?? ''} onChange={(e) => set('welcomeMessage', e.target.value)} />
        </Field>
        {form.welcomeMessage?.trim() && (
          <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px]">{renderTemplate(form.welcomeMessage)}</p>
        )}
      </section>

      <section className="space-y-4">
        <SectionLabel>Booking rules</SectionLabel>
        <div className="grid gap-4 sm:grid-cols-2">
          <NumberField label="Time between start times" suffix="minutes" value={form.slotIntervalMinutes} onChange={(n) => set('slotIntervalMinutes', n)} hint="How often a new time is offered." />
          <NumberField label="Break after each appointment" suffix="minutes" value={form.bufferMinutes} onChange={(n) => set('bufferMinutes', n)} />
          <NumberField label="Earliest booking" suffix="min ahead" value={form.minNoticeMinutes} onChange={(n) => set('minNoticeMinutes', n)} hint="No bookings closer to the start than this." />
          <NumberField label="Furthest booking" suffix="days ahead" value={form.maxAdvanceDays} onChange={(n) => set('maxAdvanceDays', n)} />
          <NumberField label="Client can cancel until" suffix="h before" value={form.cancellationNoticeHours} onChange={(n) => set('cancellationNoticeHours', n)} />
          <Field label="Time zone" hint="Every time on your booking page, panel and emails is shown in this zone.">
            <select className={inputClass} value={form.timeZone} onChange={(e) => set('timeZone', e.target.value)}>
              {[...new Set([form.timeZone, ...timeZones()])].map((zone) => (
                <option key={zone} value={zone}>
                  {zone.replace(/_/g, ' ')}
                </option>
              ))}
            </select>
          </Field>
        </div>
        {zoneChanged && (
          <p className="rounded-xl border border-warning/30 bg-warning/10 px-3.5 py-2.5 text-[13px]">
            Bookings you already have keep their real moment and are shown in the new zone, so their clock time may change.
            Your opening hours keep their clock times (9:00 stays 9:00, now in {form.timeZone.replace(/_/g, ' ')}).
          </p>
        )}
      </section>

      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={!dirty || busy} onClick={save}>
        {busy ? 'Saving…' : dirty ? 'Save settings' : 'Saved'}
      </Button>
    </div>
  );
}
