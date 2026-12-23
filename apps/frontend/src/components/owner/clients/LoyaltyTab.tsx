import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getLoyaltyOverview } from '../../../api/owner';
import { useAsync } from '../../../hooks/useAsync';
import { entryTitle, pointsText, signed } from '../../../lib/loyalty';
import { formatDateShort, formatTime } from '../../../lib/time';
import Button from '../../ui/Button';
import EmptyState from '../../ui/EmptyState';
import ErrorNotice from '../../ui/ErrorNotice';
import SectionLabel from '../../ui/SectionLabel';
import Spinner from '../../ui/Spinner';
import ClientSheet from '../ClientSheet';
import { t } from '../../../i18n';

/** Clients > Loyalty: who has points and what happened lately. Empty while the program is off. */
export default function LoyaltyTab() {
  const overview = useAsync(getLoyaltyOverview, 'loyalty-overview');
  const [selected, setSelected] = useState<string | null>(null);

  if (overview.error) return <ErrorNotice message={overview.error} onRetry={overview.reload} />;
  if (!overview.data) return <Spinner />;
  const data = overview.data;

  if (!data.enabled) {
    return (
      <div className="mx-auto w-full max-w-5xl">
        <EmptyState icon="loyalty" title={t('o.theLoyaltyProgramIsOff')}>
          <p>{t('o.clientsEarnNothingAndSee')}</p>
          <Link to="/settings?tab=loyalty" className="mt-4 inline-flex h-11 items-center rounded-xl bg-brand px-4 text-[14px] font-bold text-on-brand">
            {t('o.setUpLoyalty')}
          </Link>
        </EmptyState>
      </div>
    );
  }

  return (
    <div className="mx-auto w-full max-w-5xl space-y-6 px-4 py-4 pb-8">
      <div className="flex flex-wrap items-center gap-3">
        <div className="grid w-full grid-cols-2 gap-3 sm:w-auto sm:flex-1 sm:max-w-md">
          <div className="rounded-2xl border border-hud-border bg-card-bg p-3.5">
            <div className="font-display text-[24px] font-bold leading-none">{data.clientsWithPoints}</div>
            <div className="mt-1 text-[12px] text-text-dimmed">{data.clientsWithPoints === 1 ? t('o.clientWithPoints') : t('o.clientsWithPoints')}</div>
          </div>
          <div className="rounded-2xl border border-hud-border bg-card-bg p-3.5">
            <div className="font-display text-[24px] font-bold leading-none">{data.pointsOutstanding}</div>
            <div className="mt-1 text-[12px] text-text-dimmed">{t('o.pointsOutstanding')}</div>
          </div>
        </div>
        <Link to="/settings?tab=loyalty" className="w-full sm:w-auto">
          <Button variant="soft" block>
            <span className="material-symbols-outlined text-[18px]">tune</span>
            {t('o.rulesAndRewards')}
          </Button>
        </Link>
      </div>

      <div className="grid grid-cols-1 gap-6 md:grid-cols-2 [&>*]:min-w-0">
        <section aria-label={t('o.balances')}>
          <SectionLabel className="mb-2">{t('o.balances')}</SectionLabel>
          {data.top.length === 0 ? (
            <p className="rounded-2xl border border-dashed border-hud-border px-4 py-6 text-center text-[13px] text-text-dimmed">
              {t('o.noOneHasPointsYet')}
            </p>
          ) : (
            <ul className="divide-y divide-hud-border rounded-2xl border border-hud-border bg-card-bg">
              {data.top.map((line) => (
                <li key={line.clientId}>
                  <button type="button" onClick={() => setSelected(line.clientId)} className="flex w-full items-center gap-3 px-4 py-3 text-left hover:bg-hover">
                    <span className="min-w-0 flex-1 truncate text-[15px] font-semibold">{line.clientName}</span>
                    <span className="shrink-0 rounded-full bg-brand/12 px-2.5 py-0.5 text-[13px] font-bold text-brand">{pointsText(line.balance)}</span>
                    <span className="material-symbols-outlined text-text-dimmed">chevron_right</span>
                  </button>
                </li>
              ))}
            </ul>
          )}
        </section>

        <section aria-label={t('o.recentActivity')}>
          <SectionLabel className="mb-2">{t('o.recentActivity')}</SectionLabel>
          {data.recent.length === 0 ? (
            <p className="rounded-2xl border border-dashed border-hud-border px-4 py-6 text-center text-[13px] text-text-dimmed">{t('o.nothingYet')}</p>
          ) : (
            <ul className="divide-y divide-hud-border rounded-2xl border border-hud-border bg-card-bg">
              {data.recent.map((a) => (
                <li key={a.id} className="flex items-center gap-3 px-4 py-2.5">
                  <span className="min-w-0 flex-1">
                    <span className="block truncate text-[14px] font-semibold">{a.clientName}</span>
                    <span className="block truncate text-[12px] text-text-dimmed">
                      {entryTitle({ ...a, appointmentId: null, rewardId: null, reversesId: null })}
                      {a.rewardName ? `: ${a.rewardName}` : ''} · {formatDateShort(a.createdAt)}, {formatTime(a.createdAt)}
                    </span>
                  </span>
                  <span className={`shrink-0 text-[14px] font-bold ${a.points < 0 ? 'text-danger' : 'text-success'}`}>{signed(a.points)}</span>
                </li>
              ))}
            </ul>
          )}
        </section>
      </div>
      {selected && <ClientSheet clientId={selected} onClose={() => setSelected(null)} onChanged={overview.reload} />}
    </div>
  );
}
