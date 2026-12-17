import type { Group, OwnerService } from '../../../api/types';
import type { FilterDraft } from '../../../lib/segments';
import Field from '../../ui/Field';
import Segmented from '../../ui/Segmented';
import SectionLabel from '../../ui/SectionLabel';
import { inputClass } from '../../ui/classes';

interface ClientFiltersProps {
  draft: FilterDraft;
  onChange: (next: FilterDraft) => void;
  services: OwnerService[];
  groups: Group[];
  /** The points filter is only offered while the loyalty program is on. */
  loyaltyEnabled?: boolean;
}

/** The filters of the Clients page; a saved segment is exactly this form with a name. */
export default function ClientFilters({ draft, onChange, services, groups, loyaltyEnabled = false }: ClientFiltersProps) {
  const set = <K extends keyof FilterDraft>(key: K, value: FilterDraft[K]) => onChange({ ...draft, [key]: value });
  const toggleService = (id: string) =>
    set('serviceIds', draft.serviceIds.includes(id) ? draft.serviceIds.filter((s) => s !== id) : [...draft.serviceIds, id]);

  return (
    <div className="space-y-5">
      <div>
        <SectionLabel className="mb-2">Services done</SectionLabel>
        {services.length === 0 ? (
          <p className="text-[13px] text-text-dimmed">Add services first, then you can find who had them.</p>
        ) : (
          <div className="flex flex-wrap gap-2">
            {services.map((service) => {
              const on = draft.serviceIds.includes(service.id);
              return (
                <button
                  key={service.id}
                  type="button"
                  aria-pressed={on}
                  onClick={() => toggleService(service.id)}
                  className={`inline-flex h-9 items-center gap-2 rounded-full border px-3.5 text-[13px] font-semibold transition-colors ${
                    on ? 'border-brand bg-brand/12 text-text-main' : 'border-hud-border text-text-dimmed hover:text-text-main'
                  }`}
                >
                  <span className="h-2.5 w-2.5 shrink-0 rounded-full" style={{ backgroundColor: service.color }} aria-hidden />
                  {service.name}
                </button>
              );
            })}
          </div>
        )}
        {draft.serviceIds.length > 1 && (
          <div className="mt-3">
            <Segmented
              label="Match services"
              value={draft.serviceMatch}
              options={[
                { value: 'ANY', label: 'Any of these' },
                { value: 'ALL', label: 'All of these' },
              ]}
              onChange={(value) => set('serviceMatch', value)}
            />
          </div>
        )}
      </div>

      <Field label="Group">
        <select className={inputClass} value={draft.groupId} onChange={(e) => set('groupId', e.target.value)}>
          <option value="">Any group</option>
          {groups.map((g) => (
            <option key={g.id} value={g.id}>
              {g.name}
            </option>
          ))}
        </select>
      </Field>

      <div>
        <SectionLabel className="mb-2">Last visit</SectionLabel>
        <div className="space-y-3">
          <Field label="Not seen for (months)" hint="Stays current as time passes, which suits a saved segment.">
            <input className={inputClass} inputMode="numeric" value={draft.notSeenForMonths} placeholder="e.g. 3" onChange={(e) => set('notSeenForMonths', e.target.value)} />
          </Field>
          <div className="grid grid-cols-2 gap-3">
            <Field label="Before">
              <input className={inputClass} type="date" value={draft.lastVisitBefore} onChange={(e) => set('lastVisitBefore', e.target.value)} />
            </Field>
            <Field label="After">
              <input className={inputClass} type="date" value={draft.lastVisitAfter} onChange={(e) => set('lastVisitAfter', e.target.value)} />
            </Field>
          </div>
        </div>
      </div>

      <div>
        <SectionLabel className="mb-2">Number of visits</SectionLabel>
        <div className="grid grid-cols-2 gap-3">
          <Field label="At least">
            <input className={inputClass} inputMode="numeric" value={draft.minVisits} placeholder="Any" onChange={(e) => set('minVisits', e.target.value)} />
          </Field>
          <Field label="At most">
            <input className={inputClass} inputMode="numeric" value={draft.maxVisits} placeholder="Any" onChange={(e) => set('maxVisits', e.target.value)} />
          </Field>
        </div>
      </div>

      {loyaltyEnabled && (
        <div>
          <SectionLabel className="mb-2">Loyalty points</SectionLabel>
          <div className="grid grid-cols-2 gap-3">
            <Field label="At least">
              <input className={inputClass} inputMode="numeric" value={draft.minPoints} placeholder="Any" onChange={(e) => set('minPoints', e.target.value)} />
            </Field>
            <Field label="At most">
              <input className={inputClass} inputMode="numeric" value={draft.maxPoints} placeholder="Any" onChange={(e) => set('maxPoints', e.target.value)} />
            </Field>
          </div>
        </div>
      )}

      <Field label="Marketing consent" hint="Only clients who agreed can be in a campaign list.">
        <select className={inputClass} value={draft.consent} onChange={(e) => set('consent', e.target.value as FilterDraft['consent'])}>
          <option value="any">Any</option>
          <option value="yes">Agreed to hear from me</option>
          <option value="no">Did not agree</option>
        </select>
      </Field>
    </div>
  );
}
