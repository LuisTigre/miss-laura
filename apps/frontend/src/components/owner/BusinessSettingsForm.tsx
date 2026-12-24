import { useEffect, useState } from 'react';
import { getProfile, getSettings, listServices, listSurveys, saveProfile, saveSettings } from '../../api/owner';
import type { BusinessProfile, ServiceSelection, Settings } from '../../api/types';
import { BrandFields, CurrencyField, PlaceFields } from './BusinessProfileFields';
import { Link, useSearchParams } from 'react-router-dom';
import { PLACEHOLDERS, renderTemplate } from '../../lib/messageTemplate';
import { bookingIndexLink } from '../../lib/links';
import { MODES_LABEL, SELECTION_LABEL, modesChoice, modesFromChoice, type ModesChoice } from '../../lib/rules';
import Button from '../../components/ui/Button';
import CopyButton from '../../components/ui/CopyButton';
import ErrorNotice from '../../components/ui/ErrorNotice';
import ChoiceField from '../../components/ui/ChoiceField';
import Field from '../../components/ui/Field';
import { hoursLabel } from '../../lib/timingLabels';
import SectionLabel from '../../components/ui/SectionLabel';
import Spinner from '../../components/ui/Spinner';
import Toggle from '../../components/ui/Toggle';
import { inputClass } from '../../components/ui/classes';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { lazy, t } from '../../i18n';

/** The parts of the Business tab; each is short and has its own save button. */
type Section = 'page' | 'contact' | 'booking' | 'payments' | 'messages';

const SECTIONS: { value: Section; label: string; icon: string }[] = lazy([
  { value: 'page', label: 'o.section.page', icon: 'storefront' },
  { value: 'contact', label: 'o.section.contact', icon: 'call' },
  { value: 'booking', label: 'o.section.booking', icon: 'event_available' },
  { value: 'payments', label: 'o.section.payments', icon: 'payments' },
  { value: 'messages', label: 'o.section.messages', icon: 'mail' },
]);

/** Which fields each part holds, to mark the parts with changes not yet saved. */
const SETTINGS_FIELDS: Record<Section, (keyof Settings)[]> = {
  page: ['businessName', 'bookingIntro'],
  contact: ['contactPhone', 'instagramHandle'],
  booking: [
    'serviceSelection',
    'defaultServiceId',
    'timeOnlyDurationMinutes',
    'showPrices',
    'askAgreedPrice',
    'surveyId',
    'cancellationNoticeHours',
  ],
  payments: ['paymentModes', 'manualPaymentInstructions'],
  messages: ['confirmationMessage', 'welcomeMessage'],
};
const PROFILE_FIELDS: Record<Section, (keyof BusinessProfile)[]> = {
  page: ['logoUrl', 'coverUrl', 'brandColor'],
  contact: ['whatsapp', 'address'],
  booking: [],
  payments: ['defaultCurrency'],
  messages: [],
};

function NumberField({
  label,
  hint,
  suffix,
  value,
  onChange,
}: {
  label: string;
  hint?: string;
  suffix: string;
  value: number;
  onChange: (n: number) => void;
}) {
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
  const [params, setParams] = useSearchParams();
  const section: Section = SECTIONS.some((x) => x.value === params.get('section')) ? (params.get('section') as Section) : 'page';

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
  const savedForm = JSON.parse(saved) as Settings;
  const savedProf = JSON.parse(savedProfile) as BusinessProfile;
  const changedIn = (sec: Section) =>
    SETTINGS_FIELDS[sec].some((k) => JSON.stringify(form[k]) !== JSON.stringify(savedForm[k])) ||
    PROFILE_FIELDS[sec].some((k) => JSON.stringify(profile[k]) !== JSON.stringify(savedProf[k]));

  const save = async () => {
    if (!form.businessName.trim()) return setError(t('o.pleaseEnterTheBusinessName'));
    const numbers = [form.cancellationNoticeHours, form.timeOnlyDurationMinutes];
    if (numbers.some((n) => !Number.isFinite(n))) return setError(t('o.pleaseFillInAllThe'));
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
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="mx-auto w-full max-w-2xl space-y-6 px-4 py-4 pb-8">
      <nav aria-label={t('o.businessSections')} className="-mx-4 flex gap-2 overflow-x-auto px-4 pb-1">
        {SECTIONS.map((x) => (
          <button
            key={x.value}
            type="button"
            aria-current={section === x.value ? 'page' : undefined}
            onClick={() => setParams({ tab: 'business', section: x.value }, { replace: true })}
            className={`relative flex shrink-0 items-center gap-1.5 rounded-full border px-3.5 py-2 text-[13px] font-semibold transition-colors ${
              section === x.value ? 'border-brand bg-brand/10 text-brand' : 'border-hud-border text-text-dimmed hover:bg-hover hover:text-text-main'
            }`}
          >
            <span className="material-symbols-outlined text-[18px]">{x.icon}</span>
            {x.label}
            {changedIn(x.value) && <span className="h-2 w-2 rounded-full bg-warning" aria-label={t('o.notSavedYet')} />}
          </button>
        ))}
      </nav>

      {section === 'page' && (
        <>
          <section className="rounded-2xl border border-hud-border bg-card-bg p-4">
            <SectionLabel>{t('o.yourBookingPage')}</SectionLabel>
            <p className="mt-1.5 text-[13px] text-text-dimmed">{t('o.thisPageListsTheLinks')}</p>
            <div className="mt-3 flex items-center gap-3">
              <code className="min-w-0 flex-1 truncate rounded-lg bg-sunken px-3 py-2 text-[13px]">{bookingIndexLink()}</code>
              <CopyButton text={bookingIndexLink()} label={t('o.copy')} />
            </div>
          </section>

          <section className="space-y-4">
            <SectionLabel>{t('o.businessDetails')}</SectionLabel>
            <Field label={t('o.businessName')}>
              <input className={inputClass} value={form.businessName} onChange={(e) => set('businessName', e.target.value)} maxLength={120} />
            </Field>
            <Field label={t('o.textOnTheBookingPage')} hint={t('o.aShortWelcomeShownAbove')}>
              <textarea
                className={`${inputClass} min-h-24 resize-none`}
                value={form.bookingIntro ?? ''}
                onChange={(e) => set('bookingIntro', e.target.value)}
              />
            </Field>
          </section>
          <BrandFields profile={profile} onChange={setProfile} />
        </>
      )}

      {section === 'contact' && (
        <section className="space-y-4">
          <SectionLabel>{t('o.contactAndPlace')}</SectionLabel>
          <div className="grid gap-4 sm:grid-cols-2">
            <Field label={t('o.phone')}>
              <input
                className={inputClass}
                type="tel"
                inputMode="tel"
                value={form.contactPhone ?? ''}
                onChange={(e) => set('contactPhone', e.target.value)}
              />
            </Field>
            <Field label="Instagram">
              <input
                className={inputClass}
                value={form.instagramHandle ?? ''}
                onChange={(e) => set('instagramHandle', e.target.value)}
                placeholder="misslaura"
              />
            </Field>
          </div>
          <PlaceFields profile={profile} onChange={setProfile} />
        </section>
      )}

      {section === 'booking' && (
        <>
          <section className="space-y-4">
            <SectionLabel>{t('o.defaultsForEveryGroup')}</SectionLabel>
            <p className="-mt-2 text-[13px] text-text-dimmed">{t('o.aGroupALinkOr')}</p>
            <Field label={t('o.whatTheClientDoes')}>
              <select
                className={inputClass}
                value={form.serviceSelection}
                onChange={(e) => set('serviceSelection', e.target.value as ServiceSelection)}
              >
                {(Object.keys(SELECTION_LABEL) as ServiceSelection[]).map((key) => (
                  <option key={key} value={key}>
                    {SELECTION_LABEL[key]}
                  </option>
                ))}
              </select>
            </Field>
            {form.serviceSelection === 'PRESET' && (
              <Field label={t('o.theServiceThatIsBooked')}>
                <select className={inputClass} value={form.defaultServiceId ?? ''} onChange={(e) => set('defaultServiceId', e.target.value || null)}>
                  <option value="">{t('o.chooseAService')}</option>
                  {(services.data ?? []).map((svc) => (
                    <option key={svc.id} value={svc.id}>
                      {svc.name}
                    </option>
                  ))}
                </select>
              </Field>
            )}
            {form.serviceSelection === 'TIME_ONLY' && (
              <NumberField
                label={t('o.lengthOfTheAppointment')}
                suffix="minutes"
                value={form.timeOnlyDurationMinutes}
                onChange={(n) => set('timeOnlyDurationMinutes', n)}
                hint={t('o.usedWhenClientsOnlyPick')}
              />
            )}
            <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
              <div>
                <div className="text-[14px] font-semibold">{t('o.showPricesToClients')}</div>
                <div className="text-[12px] text-text-dimmed">{t('o.offHidesPricesOnThe')}</div>
              </div>
              <Toggle checked={form.showPrices} onChange={(v) => set('showPrices', v)} label={t('o.showPricesToClients')} />
            </div>
          </section>

          <section className="space-y-4">
            <SectionLabel>{t('o.formAndSurvey')}</SectionLabel>
            <div className="flex items-center justify-between rounded-xl border border-hud-border bg-sunken px-3.5 py-3">
              <div>
                <div className="text-[14px] font-semibold">{t('o.askForAnAgreedPrice')}</div>
                <div className="text-[12px] text-text-dimmed">{t('o.addsARequiredPriceField')}</div>
              </div>
              <Toggle checked={form.askAgreedPrice} onChange={(v) => set('askAgreedPrice', v)} label={t('o.askForAnAgreedPrice')} />
            </div>
            <Field label={t('o.survey')} hint={t('o.questionsEveryBookingAsksUnless')}>
              <select className={inputClass} value={form.surveyId ?? ''} onChange={(e) => set('surveyId', e.target.value || null)}>
                <option value="">{t('o.noSurvey')}</option>
                {(surveys.data ?? []).map((sv) => (
                  <option key={sv.id} value={sv.id}>
                    {sv.name}
                  </option>
                ))}
              </select>
            </Field>
          </section>
          <section className="space-y-4">
            <SectionLabel>{t('o.cancellations')}</SectionLabel>
            <ChoiceField
              label={t('o.clientCanCancelUntil')}
              value={form.cancellationNoticeHours}
              choices={[0, 2, 6, 12, 24, 48, 72, 168]}
              format={hoursLabel}
              onChange={(n) => set('cancellationNoticeHours', n)}
            />
            <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px] text-text-dimmed">
              {t('o.timingRulesMoved')}{' '}
              <Link to="/availability" className="font-semibold text-brand">
                {t('o.goToAvailability')}
              </Link>
            </p>
          </section>
        </>
      )}

      {section === 'payments' && (
        <section className="space-y-4">
          <SectionLabel>{t('o.section.payments')}</SectionLabel>
          <Field label={t('o.howClientsPay')}>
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
            <Field label={t('o.paymentInstructions')} hint={t('o.shownOnTheConfirmationPage')}>
              <textarea
                className={`${inputClass} min-h-24 resize-y`}
                value={form.manualPaymentInstructions ?? ''}
                placeholder={t('o.transferToPl0000000000')}
                onChange={(e) => set('manualPaymentInstructions', e.target.value)}
              />
            </Field>
          )}
          <CurrencyField profile={profile} onChange={setProfile} />
        </section>
      )}

      {section === 'messages' && (
        <section className="space-y-4">
          <SectionLabel>{t('o.section.messages')}</SectionLabel>
          <p className="text-[12px] text-text-dimmed">
            {t('o.placeholdersForTheTextsBelow')} {PLACEHOLDERS.join(' ')}
          </p>
          <Field label={t('o.confirmationMessage')} hint={t('o.replacesTheOpeningSentenceOf')}>
            <textarea
              className={`${inputClass} min-h-20 resize-y`}
              value={form.confirmationMessage ?? ''}
              onChange={(e) => set('confirmationMessage', e.target.value)}
            />
          </Field>
          {form.confirmationMessage?.trim() && (
            <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px]">{renderTemplate(form.confirmationMessage)}</p>
          )}
          <Field label={t('o.welcomeMessage')} hint={t('o.anExtraParagraphInThe')}>
            <textarea
              className={`${inputClass} min-h-20 resize-y`}
              value={form.welcomeMessage ?? ''}
              onChange={(e) => set('welcomeMessage', e.target.value)}
            />
          </Field>
          {form.welcomeMessage?.trim() && (
            <p className="rounded-xl border border-hud-border bg-sunken px-3.5 py-2.5 text-[13px]">{renderTemplate(form.welcomeMessage)}</p>
          )}
        </section>
      )}

      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={!dirty || busy} onClick={save}>
        {busy ? t('o.saving') : dirty ? t('o.saveSettings') : t('o.saved')}
      </Button>
    </div>
  );
}
