import type { AppointmentStatus } from '../api/types';

export const STATUS_LABEL: Record<AppointmentStatus, string> = {
  AWAITING_PAYMENT: 'Awaiting deposit',
  CONFIRMED: 'Confirmed',
  CANCELLED: 'Cancelled',
  COMPLETED: 'Completed',
  NO_SHOW: 'No-show',
};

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
