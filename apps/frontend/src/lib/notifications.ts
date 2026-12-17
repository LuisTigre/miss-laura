import type { NotificationStatus } from '../api/types';

export const NOTIFICATION_KIND_LABEL: Record<string, string> = {
  CLIENT_CONFIRMATION: 'Booking confirmation',
  OWNER_NEW_BOOKING: 'New booking copy',
  CLIENT_REMINDER: 'Reminder',
  CLIENT_RESCHEDULED: 'Appointment moved',
  CLIENT_CANCELLED: 'Cancellation',
  CLIENT_REVIEW_REQUEST: 'Review request',
  OWNER_CANCELLED: 'Cancellation copy',
  OWNER_TEST: 'Test email',
  CLIENT_REMINDER_SMS: 'Text reminder',
  OWNER_TEST_SMS: 'Test text',
  CALENDAR_UPSERT: 'Calendar: add or update',
  CALENDAR_DELETE: 'Calendar: remove',
};

export function notificationKindLabel(kind: string): string {
  return NOTIFICATION_KIND_LABEL[kind] ?? kind;
}

export const NOTIFICATION_STATUS_LABEL: Record<NotificationStatus, string> = {
  PENDING: 'Scheduled',
  SENT: 'Sent',
  FAILED: 'Failed',
  SKIPPED: 'Not sent',
  CANCELLED: 'Cancelled',
};

export const NOTIFICATION_STATUS_CLASS: Record<NotificationStatus, string> = {
  PENDING: 'bg-brand/15 text-brand',
  SENT: 'bg-success/15 text-success',
  FAILED: 'bg-danger/10 text-danger',
  SKIPPED: 'bg-warning/15 text-warning',
  CANCELLED: 'bg-hover text-text-dimmed',
};
