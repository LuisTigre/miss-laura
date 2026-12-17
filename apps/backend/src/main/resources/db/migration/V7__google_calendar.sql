-- Phase 3: Google Calendar sync. Off by default; the owner turns it on once the calendar is shared with the service account.
ALTER TABLE booking.notification_settings ADD COLUMN calendar_sync_enabled boolean NOT NULL DEFAULT false;

-- Which Google event belongs to which appointment, so a change updates the event instead of adding a second one.
CREATE TABLE booking.calendar_event (
    appointment_id uuid PRIMARY KEY,
    event_id       varchar(200) NOT NULL,
    synced_at      timestamptz  NOT NULL
);
