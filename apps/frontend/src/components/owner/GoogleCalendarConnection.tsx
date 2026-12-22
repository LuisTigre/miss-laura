import { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { chooseGoogleCalendar, disconnectGoogle, getGoogleConnection, listGoogleCalendars, startGoogleConnection } from '../../api/owner';
import type { GoogleCalendarOption, GoogleConnection } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { confirmDialog } from '../Shared/confirmDialog';
import Button from '../ui/Button';
import Field from '../ui/Field';
import { inputClass } from '../ui/classes';

const REASONS: Record<string, string> = {
  denied: 'You did not allow access in Google, so nothing was connected.',
  calendar_permission: 'Google did not give access to your calendar. Connect again and leave the calendar box ticked.',
  expired: 'The connection took too long or was started elsewhere. Please try again.',
  exchange: 'Google did not finish the connection. Please try again.',
  google: 'Google did not finish the connection. Please try again.',
};

/**
 * Connects the owner's own Google account, so appointments go to their calendar. Google sends the browser back here
 * with ?google=connected or ?google=error&reason=…, which is shown once and then removed from the address.
 */
export default function GoogleCalendarConnection({ serviceAccountEmail, serverCalendarId, onChange }: {
  serviceAccountEmail: string | null;
  serverCalendarId: string | null;
  onChange: () => void;
}) {
  const loaded = useAsync(getGoogleConnection, 'google-connection');
  const [status, setStatus] = useState<GoogleConnection | null>(null);
  const [calendars, setCalendars] = useState<GoogleCalendarOption[] | null>(null);
  const [busy, setBusy] = useState(false);
  const [note, setNote] = useState<{ ok: boolean; text: string } | null>(null);
  const [params, setParams] = useSearchParams();

  useEffect(() => {
    // eslint-disable-next-line react-hooks/set-state-in-effect
    if (loaded.data) setStatus(loaded.data);
  }, [loaded.data]);

  useEffect(() => {
    const result = params.get('google');
    if (!result) return;
    // eslint-disable-next-line react-hooks/set-state-in-effect
    setNote(result === 'connected'
      ? { ok: true, text: 'Google Calendar is connected. New, moved and cancelled bookings will go to your calendar.' }
      : { ok: false, text: REASONS[params.get('reason') ?? ''] ?? REASONS.google });
    setParams({ tab: 'notifications' }, { replace: true });
    if (result === 'connected') onChange();
  }, [params, setParams, onChange]);

  useEffect(() => {
    if (!status?.connected || status.needsReconnect || calendars) return;
    listGoogleCalendars().then(setCalendars, () => setCalendars([]));
  }, [status, calendars]);

  if (!status) return null;

  const connect = async () => {
    setBusy(true);
    setNote(null);
    try {
      window.location.assign(await startGoogleConnection());
    } catch (err) {
      setNote({ ok: false, text: errorMessage(err) });
      setBusy(false);
    }
  };

  const choose = async (id: string) => {
    const picked = calendars?.find((c) => c.id === id);
    setBusy(true);
    setNote(null);
    try {
      setStatus(await chooseGoogleCalendar(id, picked?.name ?? id));
      setNote({ ok: true, text: 'New bookings will go to this calendar. Use "Add upcoming appointments" to copy the ones already booked.' });
      onChange();
    } catch (err) {
      setNote({ ok: false, text: errorMessage(err) });
    } finally {
      setBusy(false);
    }
  };

  const disconnect = async () => {
    const ok = await confirmDialog({
      title: 'Disconnect Google Calendar?',
      message: 'New bookings will no longer go to your calendar. Events already there stay.',
      confirmLabel: 'Disconnect',
    });
    if (!ok) return;
    setBusy(true);
    try {
      await disconnectGoogle();
      setStatus({ ...status, connected: false, needsReconnect: false, email: null, calendarId: null, calendarName: null, lastError: null });
      setCalendars(null);
      setNote(null);
      onChange();
    } catch (err) {
      setNote({ ok: false, text: errorMessage(err) });
    } finally {
      setBusy(false);
    }
  };

  const noteLine = note && (
    <p role="status" className={`text-[13px] font-semibold ${note.ok ? 'text-success' : 'text-danger'}`}>
      {note.text}
    </p>
  );

  if (!status.available) {
    return (
      <div className="space-y-2">
        {serviceAccountEmail && (
          <p className="text-[12px] text-text-dimmed">
            In Google Calendar, share <span className="font-semibold text-text-main">{serverCalendarId}</span> with{' '}
            <code className="break-all rounded bg-sunken px-1.5 py-0.5 text-[12px] text-text-main">{serviceAccountEmail}</code> and allow it to
            make changes to events.
          </p>
        )}
        {noteLine}
      </div>
    );
  }

  if (!status.connected) {
    return (
      <div className="space-y-3 rounded-2xl border border-hud-border bg-card-bg p-4">
        <p className="text-[13px] text-text-dimmed">
          Connect the Google account whose calendar should get your bookings. Google asks you once to allow it.
          {serviceAccountEmail && ' Until then, bookings keep going to the calendar shared with the server.'}
        </p>
        <Button small disabled={busy} onClick={connect}>
          {busy ? 'Opening Google…' : 'Connect Google Calendar'}
        </Button>
        {noteLine}
      </div>
    );
  }

  const options = calendars ?? [];
  const selected = status.calendarId === 'primary' ? (options.find((c) => c.primary)?.id ?? 'primary') : status.calendarId ?? 'primary';

  return (
    <div className="space-y-3 rounded-2xl border border-hud-border bg-card-bg p-4">
      <div className="text-[13px]">
        <div className="font-bold">Connected as {status.email}</div>
        {status.needsReconnect ? (
          <div className="mt-1 font-semibold text-warning">Google stopped accepting the permission, so bookings are not reaching your calendar. Connect again.</div>
        ) : (
          <div className="text-text-dimmed">Bookings go to {status.calendarName ?? 'your main calendar'}.</div>
        )}
      </div>
      {!status.needsReconnect && (
        <Field label="Calendar">
          <select className={inputClass} disabled={busy || !calendars} value={selected} onChange={(e) => choose(e.target.value)}>
            {!calendars && <option value={selected}>Loading your calendars…</option>}
            {calendars && !options.some((c) => c.id === selected) && <option value={selected}>{status.calendarName ?? 'Main calendar'}</option>}
            {options.map((c) => (
              <option key={c.id} value={c.id}>
                {c.name}
                {c.primary ? ' (main)' : ''}
              </option>
            ))}
          </select>
        </Field>
      )}
      <div className="flex flex-wrap gap-3">
        {status.needsReconnect && (
          <Button small disabled={busy} onClick={connect}>
            Reconnect
          </Button>
        )}
        <Button small variant="soft" disabled={busy} onClick={disconnect}>
          Disconnect
        </Button>
      </div>
      {noteLine}
    </div>
  );
}
