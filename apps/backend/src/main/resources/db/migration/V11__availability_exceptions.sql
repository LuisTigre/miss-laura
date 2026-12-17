-- Date-specific changes to a staff member's weekly base schedule. Slots are generated from
-- weekly_hours plus these rows, so nobody creates slots by hand for a given week.
--   DAY_OFF       no working hours at all on that date (start_time and end_time stay empty)
--   CUSTOM_HOURS  the weekly hours of that date are replaced by these ranges (several rows = several ranges)
--   EXTRA_SHIFT   a range worked on top of the weekly hours (also on a day that is normally closed)
-- Times are wall-clock times in the business time zone, like weekly_hours.
CREATE TABLE booking.availability_exception (
    id             uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    staff_id       uuid         NOT NULL REFERENCES booking.staff (id) ON DELETE CASCADE,
    exception_date date         NOT NULL,
    kind           varchar(16)  NOT NULL CHECK (kind IN ('DAY_OFF', 'CUSTOM_HOURS', 'EXTRA_SHIFT')),
    start_time     time,
    end_time       time,
    reason         varchar(200),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT availability_exception_times_check CHECK (
        (kind = 'DAY_OFF' AND start_time IS NULL AND end_time IS NULL)
        OR (kind <> 'DAY_OFF' AND start_time IS NOT NULL AND end_time IS NOT NULL AND end_time > start_time)
    )
);

CREATE INDEX availability_exception_staff_date_idx ON booking.availability_exception (staff_id, exception_date);

-- One day off per staff member and date is enough.
CREATE UNIQUE INDEX availability_exception_one_day_off_idx
    ON booking.availability_exception (staff_id, exception_date) WHERE kind = 'DAY_OFF';
