import { useEffect, useState } from 'react';
import { getSettings, listServices, saveSettings, updateService } from '../../api/owner';
import type { OwnerService, SchedulingMode, Settings } from '../../api/types';
import { formatDuration, setBusinessTimeZone, timeZones } from '../../lib/time';
import { daysLabel, hoursLabel, noticeLabel } from '../../lib/timingLabels';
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

type Timing = Pick<Settings, 'slotIntervalMinutes' | 'bufferMinutes' | 'minNoticeMinutes' | 'maxAdvanceDays' | 'cancellationNoticeHours' | 'timeZone'>;

const pick = (s: Settings): Timing => ({
  slotIntervalMinutes: s.slotIntervalMinutes,
  bufferMinutes: s.bufferMinutes,
  minNoticeMinutes: s.minNoticeMinutes,
  maxAdvanceDays: s.maxAdvanceDays,
  cancellationNoticeHours: s.cancellationNoticeHours,
  timeZone: s.timeZone,
});

/** Each active service with its way of using the hours, changed with one tap and saved at once. */
function ServiceModes({ services, onChanged }: { services: OwnerService[]; onChanged: () => void }) {
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);
  const change = async (s: OwnerService, mode: SchedulingMode) => {
    if (s.schedulingMode === mode) return;
    setBusy(s.id);
    setError(null);
    try {
      await updateService(s.id, {
        name: s.name,
        slug: s.slug,
        description: s.description ?? '',
        durationMinutes: s.durationMinutes,
        priceCents: s.priceCents,
        depositCents: s.depositCents,
        currency: s.currency,
        color: s.color,
        active: s.active,
        schedulingMode: mode,
      });
      onChanged();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusy(null);
    }
  };
  if (services.length === 0) return <p className="text-[13px] text-text-dimmed">{t('o.noServicesYetForModes')}</p>;
  return (
    <div>
      <ul className="divide-y divide-hud-border rounded-2xl border border-hud-border">
        {services.map((s) => (
          <li key={s.id} className="flex flex-wrap items-center justify-between gap-2 px-3.5 py-2.5">
            <span className="flex min-w-0 items-center gap-2">
              <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ background: s.color }} aria-hidden />
              <span className="truncate text-[14px] font-semibold">{s.name}</span>
              <span className="text-[12px] text-text-dimmed">{formatDuration(s.durationMinutes)}</span>
            </span>
            <span className="flex rounded-full border border-hud-border p-0.5" role="group" aria-label={s.name}>
              {(['FIXED_SLOTS', 'FLEXIBLE'] as SchedulingMode[]).map((m) => (
                <button
                  key={m}
                  type="button"
                  disabled={busy === s.id}
                  aria-pressed={s.schedulingMode === m}
                  onClick={() => change(s, m)}
                  className={`rounded-full px-3 py-1 text-[12px] font-bold transition-colors ${
                    s.schedulingMode === m ? 'bg-brand text-on-brand' : 'text-text-dimmed hover:text-text-main'
                  }`}
                >
                  {t(m === 'FIXED_SLOTS' ? 'o.modeWhole' : 'o.modeDivided')}
                </button>
              ))}
            </span>
          </li>
        ))}
      </ul>
      <p className="mt-2 text-[12px] text-text-dimmed">{t('o.modesExplained')}</p>
      {error && <p className="mt-1 text-[13px] font-semibold text-danger">{error}</p>}
    </div>
  );
}

const CANCELS = [0, 2, 6, 12, 24, 48, 72, 168];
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
  const active = (services.data ?? []).filter((s) => s.active);
  const divided = active.filter((s) => s.schedulingMode === 'FLEXIBLE');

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

      <div>
        <p className="mb-2 text-[14px] font-bold">{t('o.howEachServiceUsesHours')}</p>
        {services.data && <ServiceModes services={active} onChanged={services.reload} />}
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
        <ChoiceField
          label={t('o.clientCanCancelUntil')}
          value={form.cancellationNoticeHours}
          choices={CANCELS}
          format={hoursLabel}
          onChange={(n) => set('cancellationNoticeHours', n)}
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
