-- Fixed slots become ranges: each one has a start and an end, and a booking on a fixed slot holds the whole range.
-- Old migrations are untouched.

ALTER TABLE booking.slot_template ADD COLUMN end_time time;

-- Existing slots end after the group's time-only length (or the business default), but never after the next slot
-- of the same group and day starts, and never after midnight.
WITH lengths AS (
    SELECT t.id,
           extract(epoch FROM t.start_time)::int AS start_s,
           lead(extract(epoch FROM t.start_time)::int) OVER (PARTITION BY t.group_id, t.day_of_week ORDER BY t.start_time) AS next_start_s,
           coalesce(g.time_only_duration_minutes, b.time_only_duration_minutes, 360) * 60 AS length_s
    FROM booking.slot_template t
    JOIN booking.client_group g ON g.id = t.group_id
    CROSS JOIN (SELECT time_only_duration_minutes FROM booking.business_settings LIMIT 1) b
)
UPDATE booking.slot_template t
SET end_time = time '00:00' + make_interval(secs => least(l.start_s + l.length_s, coalesce(l.next_start_s, 86399), 86399))
FROM lengths l
WHERE l.id = t.id;

-- A slot at 23:59:59 cannot get a later end; it is the only case left without one.
DELETE FROM booking.slot_template WHERE end_time IS NULL OR end_time <= start_time;

ALTER TABLE booking.slot_template
    ALTER COLUMN end_time SET NOT NULL,
    ADD CONSTRAINT slot_template_end_after_start CHECK (end_time > start_time),
    ADD CONSTRAINT slot_template_no_overlap EXCLUDE USING gist (
        group_id WITH =,
        day_of_week WITH =,
        int4range(extract(epoch FROM start_time)::int, extract(epoch FROM end_time)::int) WITH &&
    );
