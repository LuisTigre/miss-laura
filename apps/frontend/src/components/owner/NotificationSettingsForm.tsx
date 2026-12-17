import { useEffect, useState } from 'react';
import { getNotificationSettings, saveNotificationSettings, sendTestEmail } from '../../api/owner';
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
import NotificationLog from './NotificationLog';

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

function ProviderStatus({ connected }: { connected: boolean }) {
  return (
    <div className="flex items-center gap-3 rounded-2xl border border-hud-border bg-card-bg p-4">
      <span className={`h-2.5 w-2.5 shrink-0 rounded-full ${connected ? 'bg-success' : 'bg-warning'}`} aria-hidden />
      <div className="min-w-0 text-[13px]">
        <div className="text-[14px] font-bold">{connected ? 'Email is connected' : 'Email is not connected yet'}</div>
        <div className="text-text-dimmed">
          {connected ? 'Messages are sent with Resend.' : 'Add RESEND_API_KEY to the server settings. Until then, messages are marked "Not sent".'}
        </div>
      </div>
    </div>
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
  const [logKey, setLogKey] = useState(0);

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
      setError('Send the reminder between 1 and 168 hours before the visit.');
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

  return (
    <div className="mx-auto w-full max-w-2xl space-y-6 px-4 py-4 pb-8">
      <ProviderStatus connected={form.emailProviderConfigured} />

      <section className="space-y-4">
        <SectionLabel>Where your copies go</SectionLabel>
        <Field label="Your email" hint={form.ownerEmail ? undefined : form.effectiveOwnerEmail ? `Using ${form.effectiveOwnerEmail} from the server settings.` : 'Needed to get a copy of every new booking.'}>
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
            {testing ? 'Sending…' : 'Send test email'}
          </Button>
          {testResult && (
            <span
              role="status"
              className={`text-[13px] font-semibold ${testResult.status === 'SENT' ? 'text-success' : testResult.status === 'FAILED' ? 'text-danger' : 'text-warning'}`}
            >
              {testResult.status === 'SENT' ? `Sent to ${testResult.recipient}` : (testResult.lastError ?? 'The email was not sent.')}
            </span>
          )}
        </div>
      </section>

      <section className="space-y-3">
        <SectionLabel>What gets sent</SectionLabel>
        <div className="divide-y divide-hud-border overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
          <ToggleRow
            title="Emails to clients"
            hint="Confirmation, appointment moved and cancellation, for clients who left an email."
            checked={form.emailEnabled}
            onChange={(v) => set('emailEnabled', v)}
          />
          <ToggleRow
            title="Copy to me"
            hint="A note for every new online booking and when a client cancels."
            checked={form.ownerCopyEnabled}
            onChange={(v) => set('ownerCopyEnabled', v)}
          />
          <ToggleRow
            title="Reminder before the visit"
            hint="A friendly email so clients remember their time."
            checked={form.reminderEmailEnabled}
            onChange={(v) => set('reminderEmailEnabled', v)}
          />
        </div>
        {form.reminderEmailEnabled && (
          <Field label="Send the reminder" hint="Only sent when the booking is made earlier than this.">
            <div className="relative">
              <input
                className={`${inputClass} pr-28`}
                inputMode="numeric"
                value={Number.isFinite(form.reminderHours) ? String(form.reminderHours) : ''}
                onChange={(e) => set('reminderHours', e.target.value === '' ? NaN : Number(e.target.value.replace(/\D/g, '')))}
              />
              <span className="pointer-events-none absolute right-3.5 top-1/2 -translate-y-1/2 text-[13px] text-text-dimmed">hours before</span>
            </div>
          </Field>
        )}
      </section>

      {error && (
        <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
      <Button block disabled={!dirty || busy} onClick={persist}>
        {busy ? 'Saving…' : dirty ? 'Save notification settings' : 'Saved'}
      </Button>

      <NotificationLog refreshKey={logKey} />
    </div>
  );
}
