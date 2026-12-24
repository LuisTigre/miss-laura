-- The Default group holds the owner's time slots. Every other group follows them and only keeps its restrictions: a
-- Default slot it does not offer, or a shorter range inside one. When the Default slots change, every group follows.

ALTER TABLE booking.client_group ADD COLUMN is_default boolean NOT NULL DEFAULT false;

UPDATE booking.client_group SET is_default = true
WHERE id = (SELECT id FROM booking.client_group ORDER BY (slug = 'default') DESC, sort_order, created_at LIMIT 1);

CREATE UNIQUE INDEX client_group_one_default_idx ON booking.client_group (is_default) WHERE is_default;

-- Slots are now edited in place, so a save may briefly shift one slot onto another before the next one moves.
ALTER TABLE booking.slot_template DROP CONSTRAINT slot_template_group_id_day_of_week_start_time_key;
ALTER TABLE booking.slot_template ADD CONSTRAINT slot_template_group_id_day_of_week_start_time_key
    UNIQUE (group_id, day_of_week, start_time) DEFERRABLE INITIALLY DEFERRED;
ALTER TABLE booking.slot_template DROP CONSTRAINT slot_template_no_overlap;
ALTER TABLE booking.slot_template ADD CONSTRAINT slot_template_no_overlap EXCLUDE USING gist (
    group_id WITH =,
    day_of_week WITH =,
    int4range(extract(epoch FROM start_time)::int, extract(epoch FROM end_time)::int) WITH &&
) DEFERRABLE INITIALLY DEFERRED;

-- A group's restriction on one Default slot: off, or a shorter range inside it. No row means the whole slot.
CREATE TABLE booking.group_slot_rule (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id   uuid    NOT NULL REFERENCES booking.client_group (id) ON DELETE CASCADE,
    slot_id    uuid    NOT NULL REFERENCES booking.slot_template (id) ON DELETE CASCADE,
    enabled    boolean NOT NULL DEFAULT true,
    start_time time,
    end_time   time,
    UNIQUE (group_id, slot_id),
    CHECK (enabled = false OR (start_time IS NOT NULL AND end_time IS NOT NULL AND end_time > start_time))
);

-- Groups that had their own slots keep what they had, as far as it fits inside the Default slots: for each Default
-- slot, the group's slot that overlaps it most, cut to the Default slot; no overlap turns that Default slot off.
-- A group with no slots of its own simply follows the Default slots.
WITH def AS (
    SELECT id FROM booking.client_group WHERE is_default
), base AS (
    SELECT t.* FROM booking.slot_template t JOIN def ON t.group_id = def.id
), own AS (
    SELECT DISTINCT t.group_id FROM booking.slot_template t WHERE t.group_id NOT IN (SELECT id FROM def)
), best AS (
    SELECT o.group_id, b.id AS slot_id, b.start_time AS base_start, b.end_time AS base_end,
           (SELECT greatest(g.start_time, b.start_time) || '|' || least(g.end_time, b.end_time)
            FROM booking.slot_template g
            WHERE g.group_id = o.group_id AND g.day_of_week = b.day_of_week
              AND g.start_time < b.end_time AND b.start_time < g.end_time
            ORDER BY least(g.end_time, b.end_time) - greatest(g.start_time, b.start_time) DESC
            LIMIT 1) AS kept
    FROM own o CROSS JOIN base b
)
INSERT INTO booking.group_slot_rule (group_id, slot_id, enabled, start_time, end_time)
SELECT group_id, slot_id,
       kept IS NOT NULL,
       CASE WHEN kept IS NULL THEN NULL ELSE split_part(kept, '|', 1)::time END,
       CASE WHEN kept IS NULL THEN NULL ELSE split_part(kept, '|', 2)::time END
FROM best
WHERE kept IS NULL OR kept <> base_start || '|' || base_end;

DELETE FROM booking.slot_template WHERE group_id NOT IN (SELECT id FROM booking.client_group WHERE is_default);
