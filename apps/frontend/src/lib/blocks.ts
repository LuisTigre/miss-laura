import type { TimeBlock } from '../api/types';
import { dayKeyOf, formatDateLong, formatTime, lastDayOf } from './time';
import { t } from '../i18n';

/** Describes a block in words: "Fri 18 Dec, all day", "18 Dec – 24 Dec", "Fri 18 Dec, 12:00 – 14:00". */
export function describeBlock(block: TimeBlock): string {
  const first = dayKeyOf(block.startAt);
  const last = lastDayOf(block.endAt);
  const wholeDays = formatTime(block.startAt) === '00:00' && formatTime(block.endAt) === '00:00';
  if (wholeDays) {
    return first === last ? t('o.valueAllDay', { value: formatDateLong(block.startAt) }) : `${formatDateLong(block.startAt)} – ${formatDateLong(new Date(new Date(block.endAt).getTime() - 1))}`;
  }
  return first === last
    ? `${formatDateLong(block.startAt)}, ${formatTime(block.startAt)} – ${formatTime(block.endAt)}`
    : `${formatDateLong(block.startAt)} ${formatTime(block.startAt)} – ${formatDateLong(block.endAt)} ${formatTime(block.endAt)}`;
}
