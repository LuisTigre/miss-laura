import type { LoyaltyEntry, LoyaltyReason, LoyaltyReward, RewardType } from '../api/types';
import { formatMoney } from './money';

export const REASON_LABEL: Record<LoyaltyReason, string> = {
  EARNED: 'Visit',
  WELCOME: 'Welcome points',
  BIRTHDAY: 'Birthday',
  REDEEMED: 'Reward used',
  EXPIRED: 'Expired',
  MANUAL_ADJUSTMENT: 'Adjusted by you',
  REVERSED: 'Taken back',
};

export const REWARD_TYPE_LABEL: Record<RewardType, string> = {
  DISCOUNT_AMOUNT: 'Money off',
  DISCOUNT_PERCENT: 'Percent off',
  FREE_SERVICE: 'Free service',
};

export const MONTHS = ['January', 'February', 'March', 'April', 'May', 'June', 'July', 'August', 'September', 'October', 'November', 'December'];

export function pointsText(points: number): string {
  return `${points} ${Math.abs(points) === 1 ? 'point' : 'points'}`;
}

export function signed(points: number): string {
  return points > 0 ? `+${points}` : String(points);
}

/** What a reward gives, e.g. "50 zł off", "20% off" or "Free Takedown". */
export function rewardBenefit(reward: LoyaltyReward, serviceName?: string): string {
  if (reward.type === 'DISCOUNT_AMOUNT') return `${formatMoney(reward.value ?? 0)} off`;
  if (reward.type === 'DISCOUNT_PERCENT') return `${reward.value ?? 0}% off`;
  return `Free ${serviceName ?? 'service'}`;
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
