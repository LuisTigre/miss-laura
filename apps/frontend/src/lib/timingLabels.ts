import { t } from '../i18n';
import { formatDuration } from './time';

/** A number of days in the largest whole unit: 7 → 1 week, 30 → 1 month, 365 → 1 year. */
export function daysLabel(days: number): string {
  if (days % 365 === 0) return t('o.pick.years', { count: days / 365 });
  if (days % 30 === 0) return t('o.pick.months', { count: days / 30 });
  if (days % 7 === 0) return t('o.pick.weeks', { count: days / 7 });
  return t('o.pick.days', { count: days });
}

/** A notice in minutes: hours or days when it is a whole number of them. */
export function noticeLabel(minutes: number): string {
  if (minutes === 0) return t('o.pick.noNotice');
  if (minutes % 1440 === 0) return t('o.pick.days', { count: minutes / 1440 });
  return formatDuration(minutes);
}

/** Hours before a visit: days when it is a whole number of them. */
export function hoursLabel(hours: number): string {
  if (hours === 0) return t('o.pick.untilStart');
  if (hours % 24 === 0) return t('o.pick.before', { time: t('o.pick.days', { count: hours / 24 }) });
  return t('o.pick.before', { time: formatDuration(hours * 60) });
}
