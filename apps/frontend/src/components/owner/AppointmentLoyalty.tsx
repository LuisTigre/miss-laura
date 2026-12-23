import { useState } from 'react';
import { getAppointmentLoyalty, redeemReward, undoReward } from '../../api/owner';
import type { LoyaltyReward, OwnerAppointment } from '../../api/types';
import { useAsync } from '../../hooks/useAsync';
import { errorMessage } from '../../lib/errors';
import { pointsText, rewardBenefit } from '../../lib/loyalty';
import { formatMoney } from '../../lib/money';
import { confirmDialog } from '../Shared/confirmDialog';
import Button from '../ui/Button';
import SectionLabel from '../ui/SectionLabel';
import { t } from '../../i18n';

interface AppointmentLoyaltyProps {
  appointment: OwnerAppointment;
  onUpdated: (appointment: OwnerAppointment) => void;
}

/** Use a reward on this appointment: the rewards she can afford, or the one already used with an Undo. Hidden while the program is off. */
export default function AppointmentLoyalty({ appointment, onUpdated }: AppointmentLoyaltyProps) {
  const stamp = `${appointment.status}:${appointment.loyalty?.rewardId ?? ''}:${appointment.totalCents}`;
  const loyalty = useAsync(() => getAppointmentLoyalty(appointment.id), `appointment-loyalty:${appointment.id}:${stamp}`);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);

  if (!loyalty.data || !loyalty.data.enabled) return null;
  const data = loyalty.data;

  const run = async (action: () => Promise<{ appointment: OwnerAppointment }>) => {
    setBusy(true);
    setError(null);
    try {
      const change = await action();
      onUpdated(change.appointment);
    } catch (err) {
      setError(errorMessage(err));
      loyalty.reload();
    } finally {
      setBusy(false);
    }
  };

  const use = async (reward: LoyaltyReward) => {
    const ok = await confirmDialog({
      title: t('o.useName', { name: reward.name }),
      message: t('o.clientnameSpendsValueOfHer', { clientName: appointment.clientName, value: pointsText(reward.pointsCost), balance: data.balance }),
      confirmLabel: t('o.useReward'),
      cancelLabel: t('o.notNow'),
    });
    if (ok) await run(() => redeemReward(appointment.id, reward.id));
  };

  const undo = async () => {
    const ok = await confirmDialog({
      title: t('o.undoTheReward'),
      message: t('o.theDiscountIsRemovedAnd', { clientName: appointment.clientName, value: data.used ? pointsText(data.used.pointsSpent) : 'points' }),
      confirmLabel: t('o.undoReward'),
      cancelLabel: t('o.keepIt'),
    });
    if (ok) await run(() => undoReward(appointment.id));
  };

  return (
    <section className="mt-5" aria-label={t('o.loyaltyReward')}>
      <div className="mb-1.5 flex items-center gap-2">
        <SectionLabel className="flex-1">{t('o.loyaltyReward')}</SectionLabel>
        <span className="rounded-full border border-hud-border px-2.5 py-0.5 text-[12px] font-bold">{pointsText(data.balance)}</span>
      </div>

      {data.used ? (
        <div className="flex items-center gap-3 rounded-xl border border-brand/40 bg-brand/10 px-3.5 py-3">
          <span className="material-symbols-outlined text-[22px] text-brand">redeem</span>
          <div className="min-w-0 flex-1">
            <div className="truncate text-[15px] font-semibold">{data.used.rewardName}</div>
            <div className="text-[12px] text-text-dimmed">
              {formatMoney(data.used.discountCents)}{' '}{t('o.offFor')}{' '}{pointsText(data.used.pointsSpent)}
            </div>
          </div>
          <Button small variant="soft" disabled={busy} onClick={undo}>
            {t('o.undo')}
          </Button>
        </div>
      ) : data.canRedeem ? (
        data.affordable.length > 0 ? (
          <ul className="divide-y divide-hud-border rounded-xl border border-hud-border bg-card-bg">
            {data.affordable.map((reward) => (
              <li key={reward.id} className="flex items-center gap-3 px-3.5 py-2.5">
                <div className="min-w-0 flex-1">
                  <div className="truncate text-[14px] font-semibold">{reward.name}</div>
                  <div className="text-[12px] text-text-dimmed">
                    {rewardBenefit(reward)} · {pointsText(reward.pointsCost)}
                  </div>
                </div>
                <Button small disabled={busy} onClick={() => use(reward)}>
                  {t('o.use')}
                </Button>
              </li>
            ))}
          </ul>
        ) : (
          <p className="rounded-xl border border-dashed border-hud-border px-3.5 py-3 text-[13px] text-text-dimmed">
            {data.nextReward ? t('o.notEnoughPointsYetValue', { value: pointsText(data.nextReward.pointsToGo), name: data.nextReward.name }) : t('o.noRewardsToUse')}
          </p>
        )
      ) : (
        <p className="rounded-xl border border-dashed border-hud-border px-3.5 py-3 text-[13px] text-text-dimmed">{data.reason ?? t('o.rewardsCannotBeUsedOn')}</p>
      )}
      {error && <p role="alert" className="mt-2 text-[13px] font-semibold text-danger">{error}</p>}
    </section>
  );
}
