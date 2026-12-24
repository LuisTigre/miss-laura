import { getSettings } from '../api/owner';
import type { EffectiveRules } from '../api/types';

/** The business-level rules: what a group inherits when it sets nothing. */
export async function getBusinessRules(): Promise<EffectiveRules> {
  const s = await getSettings();
  return {
    showPrices: s.showPrices,
    minNoticeMinutes: s.minNoticeMinutes,
    maxAdvanceDays: s.maxAdvanceDays,
    cancellationNoticeHours: s.cancellationNoticeHours,
    bufferMinutes: s.bufferMinutes,
    serviceSelection: s.serviceSelection,
    defaultServiceId: s.defaultServiceId,
    timeOnlyDurationMinutes: s.timeOnlyDurationMinutes,
    askAgreedPrice: s.askAgreedPrice,
    surveyId: s.surveyId,
    paymentModes: s.paymentModes,
    manualPaymentInstructions: s.manualPaymentInstructions,
    confirmationMessage: s.confirmationMessage,
    welcomeMessage: s.welcomeMessage,
  };
}
