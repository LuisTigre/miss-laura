import type { AppointmentStatus } from '../api/types';
import { lazy } from '../i18n';

export const STATUS_LABEL: Record<AppointmentStatus, string> = lazy({
  AWAITING_PAYMENT: 'o.awaitingDeposit',
  CONFIRMED: 'o.confirmed',
  CANCELLED: 'o.cancelled',
  COMPLETED: 'o.completed',
  NO_SHOW: 'o.noShow',
});

/** Pill colors, all from theme variables. */
export const STATUS_CLASS: Record<AppointmentStatus, string> = {
  AWAITING_PAYMENT: 'bg-warning/15 text-warning',
  CONFIRMED: 'bg-brand/15 text-brand',
  CANCELLED: 'bg-danger/10 text-danger',
  COMPLETED: 'bg-success/15 text-success',
  NO_SHOW: 'bg-warning/15 text-warning',
};

/** A tile color for a service: its own color softened into the card background, so it reads in light and dark. */
export function tileBackground(color: string): string {
  return `color-mix(in srgb, ${color} 24%, var(--bg-card))`;
}
