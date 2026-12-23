import { getOwnerAvailability, type OwnerSlotQuery } from '../api/owner';
import type { DayKey } from '../lib/time';
import { useAsync, type AsyncState } from './useAsync';

/**
 * Suggested start times (ISO instants) on one day for the owner: the group's offered times, ignoring the
 * minimum-notice rule. A null query (no group yet) offers none; the owner can still type any time.
 */
export function useSlots(query: OwnerSlotQuery | null, day: DayKey, excludeAppointmentId?: string): AsyncState<string[]> {
  const key = query ? `${query.groupId}:${query.serviceId ?? ''}:${query.durationMinutes ?? ''}:${query.staffId ?? ''}` : 'none';
  return useAsync(
    async () => (query ? ((await getOwnerAvailability(query, day, day, excludeAppointmentId)).days[day] ?? []) : []),
    `slots:${key}:${day}:${excludeAppointmentId ?? ''}`,
  );
}
