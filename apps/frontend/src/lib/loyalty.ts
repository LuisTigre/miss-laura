import type { LoyaltyEntry, LoyaltyReason, LoyaltyReward, RewardType } from '../api/types';
import { formatMoney } from './money';
import { t, lazy } from '../i18n';

export const REASON_LABEL: Record<LoyaltyReason, string> = lazy({
  EARNED: 'o.visit',
  WELCOME: 'o.welcomePoints',
  BIRTHDAY: 'o.birthday',
  REDEEMED: 'o.rewardUsed',
  EXPIRED: 'o.expired',
  MANUAL_ADJUSTMENT: 'o.adjustedByYou',
  REVERSED: 'o.takenBack',
});

export const REWARD_TYPE_LABEL: Record<RewardType, string> = lazy({
  DISCOUNT_AMOUNT: 'o.moneyOff',
  DISCOUNT_PERCENT: 'o.percentOff',
  FREE_SERVICE: 'o.freeService',
});

export const MONTHS = lazy(['o.january', 'o.february', 'o.march', 'o.april', 'o.may', 'o.june', 'o.july', 'o.august', 'o.september', 'o.october', 'o.november', 'o.december']);

export function pointsText(points: number): string {
  return t('count.point', { count: points });
}

export function signed(points: number): string {
  return points > 0 ? `+${points}` : String(points);
}

/** What a reward gives, e.g. "50 zł off", "20% off" or "Free Takedown". */
export function rewardBenefit(reward: LoyaltyReward, serviceName?: string): string {
  if (reward.type === 'DISCOUNT_AMOUNT') return t('common.amountOff', { amount: formatMoney(reward.value ?? 0) });
  if (reward.type === 'DISCOUNT_PERCENT') return t('common.percentOff', { percent: reward.value ?? 0 });
  return t('o.freeValue', { value: serviceName ?? t('common.service') });
}

export function entryTitle(entry: LoyaltyEntry): string {
  return entry.note && (entry.reason === 'MANUAL_ADJUSTMENT' || entry.reason === 'BIRTHDAY') ? `${REASON_LABEL[entry.reason]}: ${entry.note}` : REASON_LABEL[entry.reason];
}

/** Day and month as "5 March"; null when not set. */
export function birthdayText(month: number | null, day: number | null): string | null {
  return month && day ? `${day} ${MONTHS[month - 1]}` : null;
}

export function daysInMonth(month: number): number {
  return [31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31][month - 1] ?? 31;
}
