import type { NotificationStatus } from '../api/types';
import { lazy } from '../i18n';

export const NOTIFICATION_KIND_LABEL: Record<string, string> = lazy({
  CLIENT_CONFIRMATION: 'o.bookingConfirmation',
  OWNER_NEW_BOOKING: 'o.newBookingCopy',
  CLIENT_REMINDER: 'o.reminder',
  CLIENT_RESCHEDULED: 'o.appointmentMoved',
  CLIENT_CANCELLED: 'o.cancellation',
  CLIENT_REVIEW_REQUEST: 'o.reviewRequest',
  OWNER_CANCELLED: 'o.cancellationCopy',
  OWNER_TEST: 'o.testEmail',
  CLIENT_REMINDER_SMS: 'o.textReminder',
  OWNER_TEST_SMS: 'o.testText',
  CALENDAR_UPSERT: 'o.calendarAddOrUpdate',
  CALENDAR_DELETE: 'o.calendarRemove',
});

export function notificationKindLabel(kind: string): string {
  return NOTIFICATION_KIND_LABEL[kind] ?? kind;
}

export const NOTIFICATION_STATUS_LABEL: Record<NotificationStatus, string> = lazy({
  PENDING: 'o.scheduled',
  SENT: 'o.sent',
  FAILED: 'o.failed',
  SKIPPED: 'o.notSent',
  CANCELLED: 'o.cancelled',
});

export const NOTIFICATION_STATUS_CLASS: Record<NotificationStatus, string> = {
  PENDING: 'bg-brand/15 text-brand',
  SENT: 'bg-success/15 text-success',
  FAILED: 'bg-danger/10 text-danger',
  SKIPPED: 'bg-warning/15 text-warning',
  CANCELLED: 'bg-hover text-text-dimmed',
};
