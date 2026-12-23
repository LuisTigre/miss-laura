import { useState } from 'react';
import { deleteSlotOverride, saveSlotOverride } from '../../api/owner';
import type { Group, SlotOverride } from '../../api/types';
import { errorMessage } from '../../lib/errors';
import { todayKey } from '../../lib/time';
import { confirmDialog } from '../Shared/confirmDialog';
import StackSheet from '../Shared/StackSheet';
import Button from '../ui/Button';
import Field from '../ui/Field';
import Segmented from '../ui/Segmented';
import { inputClass } from '../ui/classes';
import StartTimeChips from './StartTimeChips';
import { t as tr } from '../../i18n';

type Kind = 'closed' | 'custom';

/** Change the start times of one date: close it, or replace its fixed times. Applies to one group or to all of them. */
export default function OverrideSheet({
  override,
  groups,
  defaultGroupId,
  level = 0,
  onClose,
  onSaved,
}: {
  override?: SlotOverride;
  groups: Group[];
  defaultGroupId: string;
  level?: number;
  onClose: () => void;
  onSaved: () => void;
}) {
  const [date, setDate] = useState(override?.date ?? todayKey());
  const [scope, setScope] = useState<string>(override ? (override.groupId ?? '') : defaultGroupId);
  const [kind, setKind] = useState<Kind>(override && !override.closed ? 'custom' : 'closed');
  const [times, setTimes] = useState<string[]>(override?.startTimes.map((t) => t.slice(0, 5)) ?? []);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const save = async () => {
    if (kind === 'custom' && times.length === 0) return setError(tr('o.addAtLeastOneStart'));
    setBusy(true);
    setError(null);
    try {
      await saveSlotOverride(date, scope || null, kind === 'closed', kind === 'closed' ? [] : times);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  const remove = async () => {
    if (!override) return;
    const ok = await confirmDialog({
      title: tr('o.goBackToTheWeekly'),
      message: tr('o.thisDateWillUseThe'),
      confirmLabel: tr('o.removeChange'),
      cancelLabel: tr('o.keepIt'),
    });
    if (!ok) return;
    setBusy(true);
    try {
      await deleteSlotOverride(override.id);
      onSaved();
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <StackSheet level={level} title={override ? tr('o.changeForADate') : tr('o.changeADate')} subtitle={tr('o.replacesTheWeeklyStartTimes')} onClose={onClose}>
      <div className="space-y-4 px-4 pt-4">
        <Field label={tr('o.date')}>
          <input type="date" className={inputClass} value={date} min={todayKey()} onChange={(e) => e.target.value && setDate(e.target.value)} disabled={!!override} />
        </Field>
        <Field label={tr('o.appliesTo')}>
          <select className={inputClass} value={scope} onChange={(e) => setScope(e.target.value)} disabled={!!override}>
            <option value="">{tr('o.allGroups')}</option>
            {groups.map((g) => (
              <option key={g.id} value={g.id}>
                {g.name}
              </option>
            ))}
          </select>
        </Field>
        <Segmented
          label={tr('o.whatHappensOnThatDate')}
          value={kind}
          onChange={setKind}
          options={[
            { value: 'closed', label: tr('o.closed') },
            { value: 'custom', label: tr('o.otherTimes') },
          ]}
        />
        {kind === 'custom' && <StartTimeChips times={times} onChange={setTimes} label={tr('o.thatDate')} />}
        {error && (
          <p role="alert" className="rounded-xl border border-danger/25 bg-danger/10 px-3.5 py-2.5 text-[14px] font-semibold text-danger">
            {error}
          </p>
        )}
        <Button block disabled={busy} onClick={save}>
          {busy ? tr('o.saving') : tr('o.save')}
        </Button>
        {override && (
          <Button block variant="danger" disabled={busy} onClick={remove}>
            {tr('o.removeThisChange')}
          </Button>
        )}
      </div>
    </StackSheet>
  );
}
