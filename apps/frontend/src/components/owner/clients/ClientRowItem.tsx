import type { ClientRow, Group } from '../../../api/types';
import { formatDateShort } from '../../../lib/time';
import { t } from '../../../i18n';

interface ClientRowItemProps {
  row: ClientRow;
  groups: Group[];
  /** Show the loyalty balance; only while the program is on. */
  showPoints?: boolean;
  onOpen: () => void;
}

/** One client in the list: who, group, services done and last visit. Stacks on a phone, columns on a desktop. */
export default function ClientRowItem({ row, groups, showPoints = false, onOpen }: ClientRowItemProps) {
  const group = groups.find((g) => g.id === row.groupId);
  const services = row.servicesDone.map((s) => s.name);
  return (
    <li>
      <button
        type="button"
        onClick={onOpen}
        className="flex w-full items-start gap-3 border-b border-hud-border px-4 py-3 text-left hover:bg-hover md:grid md:grid-cols-[minmax(0,1.3fr)_minmax(0,0.8fr)_minmax(0,1.4fr)_7rem_1.25rem] md:items-center"
      >
        <span className="flex min-w-0 flex-1 items-center gap-3 md:flex-none">
          <span className="flex h-10 w-10 shrink-0 items-center justify-center rounded-full bg-brand/15 font-display text-[15px] font-bold text-brand">
            {row.fullName.trim().charAt(0).toUpperCase()}
          </span>
          <span className="min-w-0 flex-1">
            <span className="flex items-center gap-1.5">
              <span className="truncate text-[15px] font-semibold">{row.fullName}</span>
              {showPoints && row.points > 0 && (
                <span className="shrink-0 rounded-full bg-brand/12 px-2 py-px text-[11px] font-bold text-brand" aria-label={t('o.pointsLoyaltyPoints', { points: row.points })}>
                  {row.points} pts
                </span>
              )}
              {row.marketingConsent && (
                <span className="material-symbols-outlined shrink-0 text-[16px] text-success" title={t('o.agreedToHearFromYou')} aria-label={t('o.agreedToMarketing')}>
                  campaign
                </span>
              )}
            </span>
            <span className="block truncate text-[12px] text-text-dimmed">{[row.phone, row.email].filter(Boolean).join(' · ') || t('o.noContactDetails')}</span>
            <span className="mt-1 block text-[12px] text-text-dimmed md:hidden">
              {group ? `${group.name} · ` : ''}
              {services.length > 0 ? services.join(', ') : t('o.noServicesDoneYet')}
              {row.lastVisit ? t('o.lastVisitValue', { value: formatDateShort(row.lastVisit) }) : ''}
            </span>
          </span>
        </span>
        <span className="hidden min-w-0 md:block">
          {group ? (
            <span className="inline-flex max-w-full items-center gap-1.5 rounded-full border border-hud-border px-2.5 py-0.5 text-[12px] font-semibold">
              <span className="h-2 w-2 shrink-0 rounded-full" style={{ backgroundColor: group.color }} aria-hidden />
              <span className="truncate">{group.name}</span>
            </span>
          ) : (
            <span className="text-[12px] text-text-dimmed">{t('o.noGroup')}</span>
          )}
        </span>
        <span className="hidden min-w-0 truncate text-[13px] md:block">{services.length > 0 ? services.join(', ') : <span className="text-text-dimmed">{t('o.noneYet')}</span>}</span>
        <span className="hidden text-[13px] md:block">
          {row.lastVisit ? formatDateShort(row.lastVisit) : <span className="text-text-dimmed">{t('o.never')}</span>}
          <span className="block text-[11px] text-text-dimmed">
            {t('count.visit', { count: row.visits })}
          </span>
        </span>
        <span className="material-symbols-outlined self-center text-text-dimmed">chevron_right</span>
      </button>
    </li>
  );
}
