import type { Group, OwnerService } from '../../../api/types';
import type { FilterDraft } from '../../../lib/segments';
import Field from '../../ui/Field';
import Segmented from '../../ui/Segmented';
import SectionLabel from '../../ui/SectionLabel';
import { inputClass } from '../../ui/classes';
import { t } from '../../../i18n';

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
        <SectionLabel className="mb-2">{t('o.servicesDone')}</SectionLabel>
        {services.length === 0 ? (
          <p className="text-[13px] text-text-dimmed">{t('o.addServicesFirstThenYou')}</p>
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
              label={t('o.matchServices')}
              value={draft.serviceMatch}
              options={[
                { value: 'ANY', label: t('o.anyOfThese') },
                { value: 'ALL', label: t('o.allOfThese') },
              ]}
              onChange={(value) => set('serviceMatch', value)}
            />
          </div>
        )}
      </div>

      <Field label={t('o.group')}>
        <select className={inputClass} value={draft.groupId} onChange={(e) => set('groupId', e.target.value)}>
          <option value="">{t('o.anyGroup')}</option>
          {groups.map((g) => (
            <option key={g.id} value={g.id}>
              {g.name}
            </option>
          ))}
        </select>
      </Field>

      <div>
        <SectionLabel className="mb-2">{t('o.lastVisit')}</SectionLabel>
        <div className="space-y-3">
          <Field label={t('o.notSeenForMonths')} hint={t('o.staysCurrentAsTimePasses')}>
            <input className={inputClass} inputMode="numeric" value={draft.notSeenForMonths} placeholder={t('o.eG3')} onChange={(e) => set('notSeenForMonths', e.target.value)} />
          </Field>
          <div className="grid grid-cols-2 gap-3">
            <Field label={t('o.before')}>
              <input className={inputClass} type="date" value={draft.lastVisitBefore} onChange={(e) => set('lastVisitBefore', e.target.value)} />
            </Field>
            <Field label={t('o.after')}>
              <input className={inputClass} type="date" value={draft.lastVisitAfter} onChange={(e) => set('lastVisitAfter', e.target.value)} />
            </Field>
          </div>
        </div>
      </div>

      <div>
        <SectionLabel className="mb-2">{t('o.numberOfVisits')}</SectionLabel>
        <div className="grid grid-cols-2 gap-3">
          <Field label={t('o.atLeast')}>
            <input className={inputClass} inputMode="numeric" value={draft.minVisits} placeholder={t('o.any')} onChange={(e) => set('minVisits', e.target.value)} />
          </Field>
          <Field label={t('o.atMost')}>
            <input className={inputClass} inputMode="numeric" value={draft.maxVisits} placeholder={t('o.any')} onChange={(e) => set('maxVisits', e.target.value)} />
          </Field>
        </div>
      </div>

      {loyaltyEnabled && (
        <div>
          <SectionLabel className="mb-2">{t('o.loyaltyPoints')}</SectionLabel>
          <div className="grid grid-cols-2 gap-3">
            <Field label={t('o.atLeast')}>
              <input className={inputClass} inputMode="numeric" value={draft.minPoints} placeholder={t('o.any')} onChange={(e) => set('minPoints', e.target.value)} />
            </Field>
            <Field label={t('o.atMost')}>
              <input className={inputClass} inputMode="numeric" value={draft.maxPoints} placeholder={t('o.any')} onChange={(e) => set('maxPoints', e.target.value)} />
            </Field>
          </div>
        </div>
      )}

      <Field label={t('o.marketingConsent')} hint={t('o.onlyClientsWhoAgreedCan')}>
        <select className={inputClass} value={draft.consent} onChange={(e) => set('consent', e.target.value as FilterDraft['consent'])}>
          <option value="any">{t('o.any')}</option>
          <option value="yes">{t('o.agreedToHearFromMe')}</option>
          <option value="no">{t('o.didNotAgree')}</option>
        </select>
      </Field>
    </div>
  );
}
