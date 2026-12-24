import { useEffect, useState } from 'react';
import { getSettings, listServices, saveSettings } from '../../api/owner';
import type { Settings } from '../../api/types';
import { formatDuration, setBusinessTimeZone, timeZones } from '../../lib/time';
import { daysLabel, noticeLabel } from '../../lib/timingLabels';
import { errorMessage } from '../../lib/errors';
import { useAsync } from '../../hooks/useAsync';
import { t } from '../../i18n';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import ChoiceField from '../ui/ChoiceField';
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

const INTERVALS = [10, 15, 20, 30, 45, 60, 90, 120];
const BUFFERS = [0, 5, 10, 15, 20, 30, 45, 60];
const NOTICES = [0, 30, 60, 120, 180, 360, 720, 1440, 2880];
const ADVANCES = [7, 14, 21, 30, 60, 90, 180, 365];

/**
 * How divided services cut your hours, how far ahead clients may book, and the time zone. For the whole business; a
 * group can set its own on the Groups page.
 */
export default function TimingRulesForm() {
  const loaded = useAsync(getSettings, 'settings-timing');
  const services = useAsync(listServices, 'owner-services-modes');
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
  const divided = (services.data ?? []).filter((s) => s.active && s.schedulingMode === 'FLEXIBLE');

  // An example of what a client sees, from 09:00 with the first divided service (or one hour).
  const length = divided[0]?.durationMinutes ?? 60;
  const example: string[] = [];
  for (let start = 9 * 60, n = 0; n < 4; start += form.slotIntervalMinutes, n++) {
    example.push(`${String(Math.floor(start / 60)).padStart(2, '0')}:${String(start % 60).padStart(2, '0')}`);
  }

  const save = async () => {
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

      <div className="rounded-2xl border border-hud-border p-4">
        <p className="text-[14px] font-bold">{t('o.dividedServices')}</p>
        <p className="mt-1 text-[13px] text-text-dimmed">
          {divided.length > 0 ? t('o.dividedServicesUsedBy', { names: divided.map((s) => s.name).join(', ') }) : t('o.dividedServicesNone')}
        </p>
        <div className="mt-3 grid gap-4 sm:grid-cols-2">
          <ChoiceField
            label={t('o.timeBetweenStartTimes')}
            value={form.slotIntervalMinutes}
            choices={INTERVALS}
            format={(n) => t('o.pick.every', { time: formatDuration(n) })}
            onChange={(n) => set('slotIntervalMinutes', n)}
          />
          <ChoiceField
            label={t('o.breakAfterEachAppointment')}
            value={form.bufferMinutes}
            choices={BUFFERS}
            format={(n) => (n === 0 ? t('o.pick.noBreak') : formatDuration(n))}
            onChange={(n) => set('bufferMinutes', n)}
          />
        </div>
        <p className="mt-3 rounded-xl bg-sunken px-3.5 py-2.5 text-[13px]">
          {t('o.dividedExample', { length: formatDuration(length), times: example.join(', ') })}
          {form.bufferMinutes > 0 && ` ${t('o.dividedExampleBreak', { time: formatDuration(form.bufferMinutes) })}`}
        </p>
      </div>

      <div className="grid gap-4 sm:grid-cols-2">
        <ChoiceField
          label={t('o.earliestBooking')}
          hint={t('o.noBookingsCloserToThe')}
          value={form.minNoticeMinutes}
          choices={NOTICES}
          format={(n) => (n === 0 ? t('o.pick.noNotice') : t('o.pick.before', { time: noticeLabel(n) }))}
          onChange={(n) => set('minNoticeMinutes', n)}
        />
        <ChoiceField
          label={t('o.furthestBooking')}
          value={form.maxAdvanceDays}
          choices={ADVANCES}
          format={(n) => t('o.pick.upTo', { time: daysLabel(n) })}
          onChange={(n) => set('maxAdvanceDays', n)}
        />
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
      <p className="text-[13px] text-text-dimmed">
        {form.minNoticeMinutes === 0
          ? t('o.timingSummaryAnyTime', { advance: daysLabel(form.maxAdvanceDays) })
          : t('o.timingSummary', { notice: noticeLabel(form.minNoticeMinutes), advance: daysLabel(form.maxAdvanceDays) })}
      </p>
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
