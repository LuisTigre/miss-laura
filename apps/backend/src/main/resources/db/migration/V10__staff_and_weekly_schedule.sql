-- Availability belongs to a staff member. The studio still has one person, so one staff row is created
-- and the existing weekly hours are attached to it; further staff rows can be added later without touching this table.
CREATE TABLE booking.staff (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       varchar(120) NOT NULL,
    active     boolean      NOT NULL DEFAULT true,
    sort_order integer      NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now()
);

INSERT INTO booking.staff (name)
SELECT business_name FROM booking.business_settings ORDER BY created_at LIMIT 1;

INSERT INTO booking.staff (name)
SELECT 'Miss Laura' WHERE NOT EXISTS (SELECT 1 FROM booking.staff);

-- weekly_hours is the fixed recurring base schedule: kept as is, now per staff member.
ALTER TABLE booking.weekly_hours ADD COLUMN staff_id uuid;

UPDATE booking.weekly_hours
SET staff_id = (SELECT id FROM booking.staff ORDER BY sort_order, created_at, id LIMIT 1);

ALTER TABLE booking.weekly_hours ALTER COLUMN staff_id SET NOT NULL;
ALTER TABLE booking.weekly_hours
    ADD CONSTRAINT weekly_hours_staff_fk FOREIGN KEY (staff_id) REFERENCES booking.staff (id) ON DELETE CASCADE;

-- Ranges may no longer overlap on the same day of the same staff member (it was: of the whole business).
ALTER TABLE booking.weekly_hours DROP CONSTRAINT weekly_hours_no_overlap;
ALTER TABLE booking.weekly_hours ADD CONSTRAINT weekly_hours_no_overlap EXCLUDE USING gist (
    staff_id WITH =,
    day_of_week WITH =,
    int4range(
        (extract(hour from start_time) * 60 + extract(minute from start_time))::int,
        (extract(hour from end_time) * 60 + extract(minute from end_time))::int
    ) WITH &&
);

CREATE INDEX weekly_hours_staff_idx ON booking.weekly_hours (staff_id, day_of_week);
