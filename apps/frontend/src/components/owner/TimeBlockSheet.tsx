import { useState } from 'react';
import { deleteTimeBlock } from '../../api/owner';
import type { TimeBlock } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { describeBlock } from '../../lib/blocks';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import { t } from '../../i18n';

export default function TimeBlockSheet({
  block,
  level = 0,
  onClose,
  onDeleted,
}: {
  block: TimeBlock;
  level?: number;
  onClose: () => void;
  onDeleted: () => void;
}) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const remove = async () => {
    const ok = await confirmDialog({
      title: t('o.removeThisTimeOff'),
      message: t('o.clientsWillBeAbleTo'),
      confirmLabel: t('o.remove'),
      cancelLabel: t('o.keepIt'),
    });
    if (!ok) return;
    setBusy(true);
    try {
      await deleteTimeBlock(block.id);
      onDeleted();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title={t('o.timeOff2')} subtitle={block.reason || undefined} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <div className="flex items-start gap-3">
          <span className="material-symbols-outlined mt-0.5 text-[20px] text-brand">event_busy</span>
          <p className="text-[15px] font-semibold">{describeBlock(block)}</p>
        </div>
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button variant="danger" block disabled={busy} onClick={remove}>
          {t('o.removeTimeOff')}
        </Button>
      </div>
    </StackSheet>
  );
}
