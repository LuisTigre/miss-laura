import { useEffect, useState } from 'react';
import { getGroupStaffRule, getLinkStaffRule, listStaff, saveGroupStaffRule, saveLinkStaffRule } from '../../api/owner';
import type { StaffChoice, StaffRule } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import SectionLabel from '../ui/SectionLabel';
import Segmented from '../ui/Segmented';
import { inputClass } from '../ui/classes';

type Choice = StaffChoice | 'INHERIT';

const HINT: Record<Choice, string> = {
  INHERIT: 'Like its group.',
  CLIENT_CHOOSES: 'The client picks who, among those who do the service, or "anyone".',
  AUTOMATIC: 'The client does not choose: the first free staff member takes it.',
  FIXED: 'Every booking goes to the same staff member.',
};

/**
 * Who takes the bookings of a group or a link. Saved as soon as it changes. Hidden while the business has no team:
 * then there is only one person.
 */
export default function StaffRuleField({ groupId, linkId }: { groupId?: string; linkId?: string }) {
  const staff = useAsync(listStaff, 'owner-staff');
  const [rule, setRule] = useState<StaffRule | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [saved, setSaved] = useState(false);

  useEffect(() => {
    const load = linkId ? getLinkStaffRule(linkId) : groupId ? getGroupStaffRule(groupId) : null;
    load?.then(setRule).catch((e) => setError(errorMessage(e)));
  }, [groupId, linkId]);

  const active = (staff.data ?? []).filter((s) => s.active);
  if (!rule || active.length === 0) return null;

  const choice: Choice = rule.staffChoice ?? (linkId ? 'INHERIT' : 'AUTOMATIC');
  const save = async (next: StaffRule) => {
    setRule(next);
    setError(null);
    setSaved(false);
    if (next.staffChoice === 'FIXED' && !next.staffId) return;
    try {
      const stored = linkId ? await saveLinkStaffRule(linkId, next) : await saveGroupStaffRule(groupId!, next);
      setRule(stored);
      setSaved(true);
    } catch (e) {
      setError(errorMessage(e));
    }
  };

  const options: { value: Choice; label: string }[] = [
    ...(linkId ? [{ value: 'INHERIT' as Choice, label: 'Group' }] : []),
    { value: 'CLIENT_CHOOSES', label: 'Client chooses' },
    { value: 'AUTOMATIC', label: 'Automatic' },
    { value: 'FIXED', label: 'Fixed' },
  ];

  return (
    <div>
      <SectionLabel className="mb-2">Who takes the booking</SectionLabel>
      <Segmented
        label="Who takes the booking"
        value={choice}
        options={options}
        onChange={(v) => {
          const c = v === 'INHERIT' ? null : (v as StaffChoice);
          void save({ staffChoice: c, staffId: c === 'FIXED' ? (rule.staffId ?? active[0].id) : null });
        }}
      />
      {choice === 'FIXED' && (
        <select
          className={`${inputClass} mt-2`}
          aria-label="Staff member"
          value={rule.staffId ?? ''}
          onChange={(e) => void save({ staffChoice: 'FIXED', staffId: e.target.value })}
        >
          {active.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>
      )}
      <p className="mt-2 text-[12px] text-text-dimmed">
        {HINT[choice]} {saved && <span className="font-semibold text-text-main">Saved.</span>}
      </p>
      {error && <p className="mt-1 text-[12px] text-danger">{error}</p>}
    </div>
  );
}
