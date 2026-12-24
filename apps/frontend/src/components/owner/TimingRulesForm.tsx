import { useEffect, useState } from 'react';
import { getSettings, saveSettings } from '../../api/owner';
import type { Settings } from '../../api/types';
import { setBusinessTimeZone, timeZones } from '../../lib/time';
import { errorMessage } from '../../lib/errors';
import { useAsync } from '../../hooks/useAsync';
import { t } from '../../i18n';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import { inputClass } from '../ui/classes';

type Timing = Pick<Settings, 'slotIntervalMinutes' | 'bufferMinutes' | 'minNoticeMinutes' | 'maxAdvanceDays' | 'timeZone'>;

const pick = (s: Settings): Timing => ({
  slotIntervalMinutes: s.slotIntervalMinutes,
  bufferMinutes: s.bufferMinutes,
  minNoticeMinutes: s.minNoticeMinutes,
  maxAdvanceDays: s.maxAdvanceDays,
  timeZone: s.timeZone,
});

function NumberField({ label, hint, suffix, value, onChange }: { label: string; hint?: string; suffix: string; value: number; onChange: (n: number) => void }) {
  return (
    <Field label={label} hint={hint}>
      <div className="relative">
        <input
          className={`${inputClass} pr-24`}
          inputMode="numeric"
          value={Number.isFinite(value) ? String(value) : ''}
          onChange={(e) => onChange(e.target.value === '' ? NaN : Number(e.target.value.replace(/\D/g, '')))}
        />
        <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[13px] text-text-dimmed">{suffix}</span>
      </div>
    </Field>
  );
}

/**
 * How the free times are cut from the hours above, how far ahead clients may book, and the time zone. For the whole
 * business; a group can set its own on the Groups page.
 */
export default function TimingRulesForm() {
  const loaded = useAsync(getSettings, 'settings-timing');
  const [form, setForm] = useState<Timing | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (loaded.data) {
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setForm(pick(loaded.data));
      setSaved(JSON.stringify(pick(loaded.data)));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!form) return <Spinner />;

  const set = <K extends keyof Timing>(key: K, value: Timing[K]) => setForm({ ...form, [key]: value });
  const dirty = JSON.stringify(form) !== saved;
  const zoneChanged = form.timeZone !== (JSON.parse(saved) as Timing).timeZone;

  const save = async () => {
    const numbers = [form.slotIntervalMinutes, form.bufferMinutes, form.minNoticeMinutes, form.maxAdvanceDays];
    if (numbers.some((n) => !Number.isFinite(n))) return setError(t('o.pleaseFillInAllThe'));
    setBusy(true);
    setError(null);
    try {
      // Start from the settings as they are now, so other changes made meanwhile in Settings are kept.
      const current = await getSettings();
      const result = await saveSettings({ ...current, ...form });
      setForm(pick(result));
      setSaved(JSON.stringify(pick(result)));
      setBusinessTimeZone(result.timeZone);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(false);
    }
  };

  return (
    <section className="space-y-4">
      <div>
        <SectionLabel>{t('o.timingRules')}</SectionLabel>
        <p className="mt-1 text-[13px] text-text-dimmed">{t('o.timingRulesHint')}</p>
      </div>
      <div className="grid gap-4 sm:grid-cols-2">
        <NumberField label={t('o.timeBetweenStartTimes')} suffix="min" value={form.slotIntervalMinutes} onChange={(n) => set('slotIntervalMinutes', n)} hint={t('o.howOftenANewTime')} />
        <NumberField label={t('o.breakAfterEachAppointment')} suffix="min" value={form.bufferMinutes} onChange={(n) => set('bufferMinutes', n)} />
        <NumberField label={t('o.earliestBooking')} suffix={t('o.minAhead')} value={form.minNoticeMinutes} onChange={(n) => set('minNoticeMinutes', n)} hint={t('o.noBookingsCloserToThe')} />
        <NumberField label={t('o.furthestBooking')} suffix={t('o.daysAhead')} value={form.maxAdvanceDays} onChange={(n) => set('maxAdvanceDays', n)} />
        <Field label={t('o.timeZone')} hint={t('o.everyTimeOnYourBooking')}>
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
          {t('o.bookingsYouAlreadyHaveKeep')} {form.timeZone.replace(/_/g, ' ')}).
        </p>
      )}
      {error && <p className="text-[13px] font-semibold text-danger">{error}</p>}
      <Button block disabled={!dirty || busy} onClick={save}>
        {busy ? t('o.saving') : dirty ? t('o.saveSettings') : t('o.saved')}
      </Button>
    </section>
  );
}
