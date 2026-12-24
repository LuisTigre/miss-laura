import type { StaffHours, StaffMember } from '../api/types';
import { t, lazy } from '../i18n';

export const STAFF_COLORS = ['#2563eb', '#16a34a', '#d97706', '#7c3aed', '#e11d48', '#0891b2', '#a8578f', '#c2410c'];

export const DAY_NAMES = lazy(['o.monday', 'o.tuesday', 'o.wednesday', 'o.thursday', 'o.friday', 'o.saturday', 'o.sunday']);

/** "09:00:00" from the server, "09:00" on screen. */
export const hhmm = (time: string) => time.slice(0, 5);

/** True when the staff member does this service (a null service: a time-only booking, which anyone takes). */
export const doesService = (staff: Pick<StaffMember, 'serviceIds'> & { allServices?: boolean }, serviceId: string | null | undefined) =>
  !serviceId || staff.allServices === true || staff.serviceIds.length === 0 || staff.serviceIds.includes(serviceId);

/** "Tue 09:00–17:00, Wed 09:00–13:00", or the business's hours. */
export function hoursSummary(hours: StaffHours[]): string {
  if (hours.length === 0) return t('o.businessHours');
  return [...hours]
    .sort((a, b) => a.dayOfWeek - b.dayOfWeek || a.startTime.localeCompare(b.startTime))
    .map((h) => `${DAY_NAMES[h.dayOfWeek - 1].slice(0, 3)} ${hhmm(h.startTime)}–${hhmm(h.endTime)}`)
    .join(', ');
}
