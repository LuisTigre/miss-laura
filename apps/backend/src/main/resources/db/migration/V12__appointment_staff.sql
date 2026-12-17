-- Every appointment belongs to a staff member. Existing appointments go to the default staff member
-- (the first active one, the same rule the application uses), then the column becomes required.
ALTER TABLE booking.appointment ADD COLUMN staff_id uuid;

UPDATE booking.appointment
SET staff_id = (SELECT id FROM booking.staff WHERE active ORDER BY sort_order, created_at, id LIMIT 1);

-- Only reached with no active staff member: fall back to any staff row (V10 always creates one).
UPDATE booking.appointment
SET staff_id = (SELECT id FROM booking.staff ORDER BY sort_order, created_at, id LIMIT 1)
WHERE staff_id IS NULL;

ALTER TABLE booking.appointment ALTER COLUMN staff_id SET NOT NULL;
ALTER TABLE booking.appointment
    ADD CONSTRAINT appointment_staff_fk FOREIGN KEY (staff_id) REFERENCES booking.staff (id);

CREATE INDEX appointment_staff_start_idx ON booking.appointment (staff_id, start_at);

-- Double booking is now refused per staff member: two people can work at the same time.
ALTER TABLE booking.appointment DROP CONSTRAINT appointment_no_double_booking;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
    staff_id WITH =,
    tstzrange(start_at, guard_end_at) WITH &&
) WHERE (status IN ('CONFIRMED', 'AWAITING_PAYMENT'));
