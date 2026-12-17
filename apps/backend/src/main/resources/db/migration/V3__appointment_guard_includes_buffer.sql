-- The double-booking guard must also keep the buffer between appointments, or two requests that race
-- past the application check could be booked closer together than the buffer allows.
-- guard_end_at is the end of the appointment plus the buffer it was booked with (set by the application,
-- because timestamptz + interval is not immutable and cannot be used in an index expression).
ALTER TABLE booking.appointment ADD COLUMN guard_end_at timestamptz;
UPDATE booking.appointment SET guard_end_at = end_at;
ALTER TABLE booking.appointment ALTER COLUMN guard_end_at SET NOT NULL;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_guard_end_check CHECK (guard_end_at >= end_at);

ALTER TABLE booking.appointment DROP CONSTRAINT appointment_no_double_booking;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
    tstzrange(start_at, guard_end_at) WITH &&
) WHERE (status = 'CONFIRMED');
