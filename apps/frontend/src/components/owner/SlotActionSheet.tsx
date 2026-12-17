import { useState } from 'react';
import { deleteTimeBlock } from '../../api/owner';
import type { TimeBlock } from '../../api/types';
import { describeBlock } from '../../lib/blocks';
import { errorMessage } from '../../lib/errors';
import { formatDay, minutesToTime, type DayKey } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';

interface SlotActionSheetProps {
  day: DayKey;
  minutes: number;
  /** The time block covering the tapped slot. Present means the slot is unavailable (blocked). */
  block?: TimeBlock;
  onClose: () => void;
  onNewAppointment: () => void;
  onBlockTime: () => void;
  onUnblocked: () => void;
}

function Option({ icon, title, hint, disabled, onClick }: { icon: string; title: string; hint: string; disabled?: boolean; onClick: () => void }) {
  return (
    <button
      type="button"
      disabled={disabled}
      onClick={onClick}
      className="flex items-center gap-3 rounded-2xl border border-hud-border bg-sunken p-4 text-left hover:border-brand disabled:opacity-50"
    >
      <span className="material-symbols-outlined text-[26px] text-brand">{icon}</span>
      <span>
        <span className="block text-[15px] font-bold">{title}</span>
        <span className="block text-[12px] text-text-dimmed">{hint}</span>
      </span>
    </button>
  );
}

/**
 * Owner calendar: what to do with a tapped slot.
 * Free slot: new appointment or block time. Blocked slot: only unblock time.
 */
export default function SlotActionSheet({ day, minutes, block, onClose, onNewAppointment, onBlockTime, onUnblocked }: SlotActionSheetProps) {
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const unblock = async () => {
    if (!block || busy) return;
    const ok = await confirmDialog({
      title: 'Unblock this time?',
      message: `${describeBlock(block)}. Clients will be able to book it again.`,
      confirmLabel: 'Unblock',
      cancelLabel: 'Keep it blocked',
    });
    if (!ok) return;
    setBusy(true);
    setError(null);
    try {
      await deleteTimeBlock(block.id);
      onUnblocked();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet
      title={`${formatDay(day, 'EEE d MMM')}, ${minutesToTime(minutes)}`}
      subtitle={block ? `Blocked${block.reason ? `: ${block.reason}` : ''}` : 'What would you like to add?'}
      onClose={onClose}
    >
      <div className="grid gap-3 px-4 pt-4">
        {block ? (
          <Option icon="lock_open" title="Unblock time" hint="Remove the time off so clients can book it" disabled={busy} onClick={unblock} />
        ) : (
          <>
            <Option icon="event_available" title="New appointment" hint="Book a client at this time" onClick={onNewAppointment} />
            <Option icon="event_busy" title="Block time" hint="Time off: clients cannot book it" onClick={onBlockTime} />
          </>
        )}
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
      </div>
    </StackSheet>
  );
}
