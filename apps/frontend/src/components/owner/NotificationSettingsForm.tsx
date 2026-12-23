import { useCallback, useEffect, useState } from 'react';
import { checkCalendar, getNotificationSettings, saveNotificationSettings, sendTestEmail, sendTestSms, syncCalendar } from '../../api/owner';
import type { NotificationLogEntry, NotificationSettings } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import Field from '../ui/Field';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import Toggle from '../ui/Toggle';
import { inputClass } from '../ui/classes';
import GoogleCalendarConnection from './GoogleCalendarConnection';
import NotificationLog from './NotificationLog';
import { t } from '../../i18n';

function ToggleRow({ title, hint, checked, onChange }: { title: string; hint: string; checked: boolean; onChange: (v: boolean) => void }) {
  return (
    <div className="flex items-center justify-between gap-4 px-4 py-3">
      <div className="min-w-0">
        <div className="text-[14px] font-bold">{title}</div>
        <div className="text-[12px] text-text-dimmed">{hint}</div>
      </div>
      <Toggle checked={checked} onChange={onChange} label={title} />
    </div>
  );
}

function ProviderStatus({ name, connected, connectedText, missing }: { name: string; connected: boolean; connectedText: string; missing: string }) {
  return (
    <div className="flex items-center gap-3 rounded-2xl border border-hud-border bg-card-bg p-4">
      <span className={`h-2.5 w-2.5 shrink-0 rounded-full ${connected ? 'bg-success' : 'bg-warning'}`} aria-hidden />
      <div className="min-w-0 text-[13px]">
        <div className="text-[14px] font-bold">{connected ? t('o.nameIsConnected', { name }) : t('o.nameIsNotConnectedYet', { name })}</div>
        <div className="text-text-dimmed">{connected ? connectedText : t('o.missingUntilThenMessagesAre', { missing })}</div>
      </div>
    </div>
  );
}

function TestResult({ result, noun }: { result: NotificationLogEntry | null; noun: string }) {
  if (!result) return null;
  return (
    <span role="status" className={`text-[13px] font-semibold ${result.status === 'SENT' ? 'text-success' : result.status === 'FAILED' ? 'text-danger' : 'text-warning'}`}>
      {result.status === 'SENT' ? t('o.sentToRecipient', { recipient: result.recipient }) : (result.lastError ?? t('o.theNounWasNotSent', { noun }))}
    </span>
  );
}

export default function NotificationSettingsForm() {
  const loaded = useAsync(getNotificationSettings, 'notification-settings');
  const [form, setForm] = useState<NotificationSettings | null>(null);
  const [saved, setSaved] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [testing, setTesting] = useState(false);
  const [testResult, setTestResult] = useState<NotificationLogEntry | null>(null);
  const [testingSms, setTestingSms] = useState(false);
  const [smsTestResult, setSmsTestResult] = useState<NotificationLogEntry | null>(null);
  const [calendarBusy, setCalendarBusy] = useState(false);
  const [calendarNote, setCalendarNote] = useState<{ ok: boolean; text: string } | null>(null);
  const [logKey, setLogKey] = useState(0);
  const reloadSettings = loaded.reload;
  const calendarChanged = useCallback(() => reloadSettings(), [reloadSettings]);

  useEffect(() => {
    if (loaded.data) {
      // Load the server's settings into the form once they arrive.
      // eslint-disable-next-line react-hooks/set-state-in-effect
      setForm(loaded.data);
      setSaved(JSON.stringify(loaded.data));
    }
  }, [loaded.data]);

  if (loaded.error) return <ErrorNotice message={loaded.error} onRetry={loaded.reload} />;
  if (!form) return <Spinner />;

  const set = <K extends keyof NotificationSettings>(key: K, value: NotificationSettings[K]) => setForm({ ...form, [key]: value });
  const dirty = JSON.stringify(form) !== saved;

  const persist = async (): Promise<boolean> => {
    if (!Number.isFinite(form.reminderHours) || form.reminderHours < 1 || form.reminderHours > 168) {
      setError(t('o.sendTheReminderBetween1'));
      return false;
    }
    setBusy(true);
    setError(null);
    try {
      const result = await saveNotificationSettings({
        ownerEmail: form.ownerEmail?.trim() || null,
        emailEnabled: form.emailEnabled,
        ownerCopyEnabled: form.ownerCopyEnabled,
        reminderEmailEnabled: form.reminderEmailEnabled,
        reminderHours: form.reminderHours,
        reminderSmsEnabled: form.reminderSmsEnabled,
        calendarSyncEnabled: form.calendarSyncEnabled,
        reviewRequestEnabled: form.reviewRequestEnabled,
      });
      setForm(result);
      setSaved(JSON.stringify(result));
      return true;
    } catch (err) {
      setError(errorMessage(err));
      return false;
    } finally {
      setBusy(false);
    }
  };

  const test = async () => {
    if (dirty && !(await persist())) return;
    setTesting(true);
    setTestResult(null);
    setError(null);
    try {
      setTestResult(await sendTestEmail());
      setLogKey((k) => k + 1);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setTesting(false);
    }
  };

  const testText = async () => {
    if (dirty && !(await persist())) return;
    setTestingSms(true);
    setSmsTestResult(null);
    setError(null);
    try {
      setSmsTestResult(await sendTestSms());
      setLogKey((k) => k + 1);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setTestingSms(false);
    }
  };

  const calendarAction = async (run: () => Promise<{ ok: boolean; text: string }>) => {
    if (dirty && !(await persist())) return;
    setCalendarBusy(true);
    setCalendarNote(null);
    setError(null);
    try {
      setCalendarNote(await run());
      setLogKey((k) => k + 1);
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setCalendarBusy(false);
    }
  };

  const checkConnection = () =>
    calendarAction(async () => {
      const result = await checkCalendar();
      return { ok: result.ok, text: result.message };
    });

  const addUpcoming = () =>
    calendarAction(async () => {
      const { queued } = await syncCalendar();
      return { ok: true, text: queued === 0 ? t('o.noUpcomingAppointmentsToAdd') : t('o.addingQueuedUpcomingValueProgress', { queued, value: t('count.upcomingAppointment', { count: queued }) }) };
    });

  return (
    <div className="mx-auto w-full max-w-2xl space-y-6 px-4 py-4 pb-8">
      <div className="space-y-3">
        <ProviderStatus name={t('common.channelEmail')} connected={form.emailProviderConfigured} connectedText={t('o.messagesAreSentWithResend')} missing={t('o.addResendApiKeyTo')} />
        <ProviderStatus name={t('common.channelSms')} connected={form.smsProviderConfigured} connectedText={t('o.messagesAreSentWithSmsapi')} missing={t('o.addSmsapiTokenToThe')} />
        <ProviderStatus
          name="Google Calendar"
          connected={form.calendarConfigured}
          connectedText={t('o.appointmentsCanBeAddedTo')}
          missing={t('o.connectYourGoogleCalendarBelow')}
        />
      </div>

      <section className="space-y-4">
        <SectionLabel>{t('o.whereYourCopiesGo')}</SectionLabel>
        <Field label={t('o.yourEmail')} hint={form.ownerEmail ? undefined : form.effectiveOwnerEmail ? t('o.usingEffectiveowneremailFromTheServer', { effectiveOwnerEmail: form.effectiveOwnerEmail }) : t('o.neededToGetACopy')}>
          <input
            className={inputClass}
            type="email"
            inputMode="email"
            autoComplete="email"
            value={form.ownerEmail ?? ''}
            onChange={(e) => set('ownerEmail', e.target.value)}
            placeholder="laura@example.com"
          />
        </Field>
        <div className="flex flex-wrap items-center gap-3">
          <Button small variant="soft" disabled={testing || busy || !(form.ownerEmail?.trim() || form.effectiveOwnerEmail)} onClick={test}>
            {testing ? t('o.sending') : t('o.sendTestEmail')}
          </Button>
          <TestResult result={testResult} noun="email" />
        </div>
      </section>

      <section className="space-y-3">
        <SectionLabel>{t('o.whatGetsSent')}</SectionLabel>
        <div className="divide-y divide-hud-border overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
          <ToggleRow
            title={t('o.emailsToClients')}
            hint={t('o.confirmationAppointmentMovedAndCancellation')}
            checked={form.emailEnabled}
            onChange={(v) => set('emailEnabled', v)}
          />
          <ToggleRow
            title={t('o.copyToMe')}
            hint={t('o.aNoteForEveryNew')}
            checked={form.ownerCopyEnabled}
            onChange={(v) => set('ownerCopyEnabled', v)}
          />
          <ToggleRow
            title={t('o.reminderBeforeTheVisit')}
            hint={t('o.aFriendlyEmailSoClients')}
            checked={form.reminderEmailEnabled}
            onChange={(v) => set('reminderEmailEnabled', v)}
          />
          <ToggleRow
            title={t('o.askForAReview')}
            hint={t('o.anEmailAfterYouMark')}
            checked={form.reviewRequestEnabled}
            onChange={(v) => set('reviewRequestEnabled', v)}
          />
          <ToggleRow
            title={t('o.textMessageReminder')}
            hint={t('o.alsoTextClientsWhoLeft')}
            checked={form.reminderSmsEnabled}
            onChange={(v) => set('reminderSmsEnabled', v)}
          />
        </div>
        {form.reminderSmsEnabled && (
          <div className="flex flex-wrap items-center gap-3">
            <Button small variant="soft" disabled={testingSms || busy || !form.smsProviderConfigured} onClick={testText}>
              {testingSms ? t('o.sending') : t('o.sendTestText')}
            </Button>
            <TestResult result={smsTestResult} noun="text" />
            <span className="text-[12px] text-text-dimmed">{t('o.goesToTheContactPhone')}</span>
          </div>
        )}
        {(form.reminderEmailEnabled || form.reminderSmsEnabled) && (
          <Field label={t('o.sendTheReminder')} hint={t('o.onlySentWhenTheBooking')}>
            <div className="relative">
              <input
                className={`${inputClass} pr-28`}
                inputMode="numeric"
                value={Number.isFinite(form.reminderHours) ? String(form.reminderHours) : ''}
                onChange={(e) => set('reminderHours', e.target.value === '' ? NaN : Number(e.target.value.replace(/\D/g, '')))}
              />
              <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[13px] text-text-dimmed">{t('o.hoursBefore')}</span>
            </div>
          </Field>
        )}
      </section>

      <section className="space-y-3">
        <SectionLabel>Google Calendar</SectionLabel>
        <div className="overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
          <ToggleRow
            title={t('o.addBookingsToMyGoogle')}
            hint={t('o.newMovedAndCancelledAppointments')}
            checked={form.calendarSyncEnabled}
            onChange={(v) => set('calendarSyncEnabled', v)}
          />
        </div>
        <GoogleCalendarConnection serviceAccountEmail={form.serviceAccountEmail} serverCalendarId={form.calendarId} onChange={calendarChanged} />
        {form.calendarSyncEnabled && form.calendarConfigured && (
          <div className="flex flex-wrap items-center gap-3">
            <Button small variant="soft" disabled={calendarBusy || busy} onClick={checkConnection}>
              {t('o.checkConnection')}
            </Button>
            <Button small variant="soft" disabled={calendarBusy || busy} onClick={addUpcoming}>
              {t('o.addUpcomingAppointments')}
            </Button>
            {calendarNote && (
              <span role="status" className={`text-[13px] font-semibold ${calendarNote.ok ? 'text-success' : 'text-danger'}`}>
                {calendarNote.text}
              </span>
            )}
          </div>
        )}
      </section>

      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={!dirty || busy} onClick={persist}>
        {busy ? t('o.saving') : dirty ? t('o.saveNotificationSettings') : t('o.saved')}
      </Button>

      <NotificationLog refreshKey={logKey} />
    </div>
  );
}
