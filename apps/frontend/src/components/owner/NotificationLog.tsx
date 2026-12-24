import { useState } from 'react';
import { listNotificationLog, retryNotification } from '../../api/owner';
import type { NotificationLogEntry } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { NOTIFICATION_STATUS_CLASS, NOTIFICATION_STATUS_LABEL, notificationKindLabel } from '../../lib/notifications';
import { formatIn } from '../../lib/time';
import Button from '../ui/Button';
import ErrorNotice from '../ui/ErrorNotice';
import SectionLabel from '../ui/SectionLabel';
import Spinner from '../ui/Spinner';
import { t } from '../../i18n';

function Row({ entry, onRetry, busy }: { entry: NotificationLogEntry; onRetry: () => void; busy: boolean }) {
  const canRetry = entry.status === 'FAILED' || entry.status === 'SKIPPED';
  const when = entry.status === 'PENDING' ? `due ${formatIn(entry.sendAt, 'd MMM HH:mm')}` : formatIn(entry.sentAt ?? entry.sendAt, 'd MMM HH:mm');
  return (
    <li className="px-4 py-3">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0">
          <div className="flex flex-wrap items-center gap-2">
            <span className="text-[14px] font-bold">{notificationKindLabel(entry.kind)}</span>
            <span className={`rounded-full px-2 py-0.5 text-[11px] font-bold ${NOTIFICATION_STATUS_CLASS[entry.status]}`}>
              {NOTIFICATION_STATUS_LABEL[entry.status]}
            </span>
          </div>
          <div className="mt-0.5 truncate text-[12px] text-text-dimmed">
            {entry.recipient ?? t('o.noAddress')} · {entry.clientName} · {when}
          </div>
          {entry.lastError && <div className="mt-1 text-[12px] text-text-dimmed">{entry.lastError}</div>}
        </div>
        {canRetry && (
          <Button small variant="soft" disabled={busy} onClick={onRetry}>
            {t('o.sendAgain')}
          </Button>
        )}
      </div>
    </li>
  );
}

/** The latest messages and how they went; a message that did not go out can be sent again. */
export default function NotificationLog({ refreshKey }: { refreshKey: number }) {
  const log = useAsync(listNotificationLog, `notification-log-${refreshKey}`);
  const [busyId, setBusyId] = useState<string | null>(null);
  const [error, setError] = useState<string | null>(null);

  const retry = async (id: string) => {
    setBusyId(id);
    setError(null);
    try {
      await retryNotification(id);
      log.reload();
    } catch (err) {
      setError(errorMessage(err));
    } finally {
      setBusyId(null);
    }
  };

  return (
    <section>
      <SectionLabel>{t('o.recentMessages')}</SectionLabel>
      <div className="mt-3 overflow-hidden rounded-2xl border border-hud-border bg-card-bg">
        {log.error ? (
          <ErrorNotice message={log.error} onRetry={log.reload} />
        ) : !log.data ? (
          <Spinner />
        ) : log.data.length === 0 ? (
          <p className="px-4 py-6 text-center text-[13px] text-text-dimmed">{t('o.nothingSentYetMessagesShow')}</p>
        ) : (
          <ul className="divide-y divide-hud-border">
            {log.data.map((entry) => (
              <Row key={entry.id} entry={entry} busy={busyId === entry.id} onRetry={() => retry(entry.id)} />
            ))}
          </ul>
        )}
      </div>
      {error && (
        <p role="alert" className="mt-3 rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
          {error}
        </p>
      )}
    </section>
  );
}
