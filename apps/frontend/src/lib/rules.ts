import type { EffectiveRules, ServiceSelection } from '../api/types';

export const SELECTION_LABEL: Record<ServiceSelection, string> = {
  CLIENT_CHOOSES: 'The client picks a service',
  PRESET: 'One service, already chosen',
  TIME_ONLY: 'Clients only pick a time',
};

export function describeHours(minutes: number): string {
  if (minutes === 0) return 'none';
  if (minutes % 1440 === 0) return `${minutes / 1440} d`;
  if (minutes % 60 === 0) return `${minutes / 60} h`;
  return `${minutes} min`;
}

/** The inherited value of a rule as a short phrase, for "Inherited: ..." hints. */
export const INHERITED_TEXT = {
  showPrices: (r: EffectiveRules) => (r.showPrices ? 'prices shown' : 'prices hidden'),
  minNoticeMinutes: (r: EffectiveRules) => describeHours(r.minNoticeMinutes),
  maxAdvanceDays: (r: EffectiveRules) => `${r.maxAdvanceDays} days`,
  cancellationNoticeHours: (r: EffectiveRules) => `${r.cancellationNoticeHours} h`,
  bufferMinutes: (r: EffectiveRules) => `${r.bufferMinutes} min`,
  serviceSelection: (r: EffectiveRules) => SELECTION_LABEL[r.serviceSelection],
  timeOnlyDurationMinutes: (r: EffectiveRules) => `${r.timeOnlyDurationMinutes} min`,
};
