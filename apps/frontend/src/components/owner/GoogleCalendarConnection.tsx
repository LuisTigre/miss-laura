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
import { t, lazy } from '../../i18n';

const REASONS: Record<string, string> = lazy({
  denied: 'o.youDidNotAllowAccess',
  calendar_permission: 'o.googleDidNotGiveAccess',
  expired: 'o.theConnectionTookTooLong',
  exchange: 'o.googleDidNotFinishThe',
  google: 'o.googleDidNotFinishThe',
});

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
      ? { ok: true, text: t('o.googleCalendarIsConnectedNew') }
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
      setNote({ ok: true, text: t('o.newBookingsWillGoTo') });
      onChange();
    } catch (err) {
      setNote({ ok: false, text: errorMessage(err) });
    } finally {
      setBusy(false);
    }
  };

  const disconnect = async () => {
    const ok = await confirmDialog({
      title: t('o.disconnectGoogleCalendar'),
      message: t('o.newBookingsWillNoLonger'),
      confirmLabel: t('o.disconnect'),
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
            {t('o.inGoogleCalendarShare')}{' '}<span className="font-semibold text-text-main">{serverCalendarId}</span> with{' '}
            <code className="break-all rounded bg-sunken px-1.5 py-0.5 text-[12px] text-text-main">{serviceAccountEmail}</code>{' '}{t('o.andAllowItToMake')}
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
          {t('o.connectTheGoogleAccountWhose')}
          {serviceAccountEmail && t('o.untilThenBookingsKeepGoing')}
        </p>
        <Button small disabled={busy} onClick={connect}>
          {busy ? t('o.openingGoogle') : t('o.connectGoogleCalendar')}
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
        <div className="font-bold">{t('o.connectedAs')}{' '}{status.email}</div>
        {status.needsReconnect ? (
          <div className="mt-1 font-semibold text-warning">{t('o.googleStoppedAcceptingThePermission')}</div>
        ) : (
          <div className="text-text-dimmed">{t('o.bookingsGoTo')}{' '}{status.calendarName ?? t('o.yourMainCalendar')}.</div>
        )}
      </div>
      {!status.needsReconnect && (
        <Field label={t('o.calendar')}>
          <select className={inputClass} disabled={busy || !calendars} value={selected} onChange={(e) => choose(e.target.value)}>
            {!calendars && <option value={selected}>{t('o.loadingYourCalendars')}</option>}
            {calendars && !options.some((c) => c.id === selected) && <option value={selected}>{status.calendarName ?? t('o.mainCalendar')}</option>}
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
            {t('o.reconnect')}
          </Button>
        )}
        <Button small variant="soft" disabled={busy} onClick={disconnect}>
          {t('o.disconnect')}
        </Button>
      </div>
      {noteLine}
    </div>
  );
}
