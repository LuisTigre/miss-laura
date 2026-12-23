import type { EffectiveRules, PaymentMode, ServiceSelection } from '../api/types';
import { t, lazy } from '../i18n';

export const SELECTION_LABEL: Record<ServiceSelection, string> = lazy({
  CLIENT_CHOOSES: 'o.theClientPicksAService',
  PRESET: 'o.oneServiceAlreadyChosen',
  TIME_ONLY: 'o.clientsOnlyPickATime',
});

export const MODES_LABEL = lazy({
  ONLINE: 'o.onlineOnly',
  MANUAL: 'o.cashOrTransferOnly',
  BOTH: 'o.theClientChooses',
} as const);

export type ModesChoice = keyof typeof MODES_LABEL;

export function modesChoice(modes: PaymentMode[] | null): ModesChoice | '' {
  if (!modes || modes.length === 0) return '';
  if (modes.length > 1) return 'BOTH';
  return modes[0] === 'ONLINE' ? 'ONLINE' : 'MANUAL';
}

export function modesFromChoice(choice: ModesChoice | ''): PaymentMode[] | null {
  if (choice === '') return null;
  if (choice === 'BOTH') return ['ONLINE', 'MANUAL'];
  return [choice];
}

export function describeHours(minutes: number): string {
  if (minutes === 0) return 'none';
  if (minutes % 1440 === 0) return `${minutes / 1440} d`;
  if (minutes % 60 === 0) return `${minutes / 60} h`;
  return `${minutes} min`;
}

/** The inherited value of a rule as a short phrase, for "Inherited: ..." hints. */
export const INHERITED_TEXT = {
  showPrices: (r: EffectiveRules) => (r.showPrices ? t('o.pricesShown') : t('o.pricesHidden')),
  minNoticeMinutes: (r: EffectiveRules) => describeHours(r.minNoticeMinutes),
  maxAdvanceDays: (r: EffectiveRules) => `${r.maxAdvanceDays} days`,
  cancellationNoticeHours: (r: EffectiveRules) => `${r.cancellationNoticeHours} h`,
  bufferMinutes: (r: EffectiveRules) => `${r.bufferMinutes} min`,
  serviceSelection: (r: EffectiveRules) => SELECTION_LABEL[r.serviceSelection],
  timeOnlyDurationMinutes: (r: EffectiveRules) => `${r.timeOnlyDurationMinutes} min`,
  askAgreedPrice: (r: EffectiveRules) => (r.askAgreedPrice ? t('o.asksForIt') : t('o.doesNotAsk')),
  paymentModes: (r: EffectiveRules) => MODES_LABEL[modesChoice(r.paymentModes) || 'ONLINE'].toLowerCase(),
};
