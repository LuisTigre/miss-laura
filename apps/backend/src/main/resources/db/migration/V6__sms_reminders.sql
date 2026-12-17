-- Phase 3: text message reminders. Off by default because every message costs money.
ALTER TABLE booking.notification_settings ADD COLUMN reminder_sms_enabled boolean NOT NULL DEFAULT false;
