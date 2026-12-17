import { getOwnerAvailability } from '../api/owner';
import type { DayKey } from '../lib/time';
import { useAsync, type AsyncState } from './useAsync';

/** Free start times (ISO instants) on one day for the owner; ignores the minimum-notice rule. */
export function useSlots(durationMinutes: number, day: DayKey, excludeAppointmentId?: string): AsyncState<string[]> {
  return useAsync(
    async () => (await getOwnerAvailability(durationMinutes, day, day, excludeAppointmentId)).days[day] ?? [],
    `slots:${durationMinutes}:${day}:${excludeAppointmentId ?? ''}`,
  );
}
