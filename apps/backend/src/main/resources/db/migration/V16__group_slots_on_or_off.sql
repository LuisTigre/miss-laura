-- A group now only turns Default slots on or off; it no longer shortens them. Shortened slots become whole again, and
-- a rule row only marks a Default slot the group does not offer.
DELETE FROM booking.group_slot_rule WHERE enabled;
ALTER TABLE booking.group_slot_rule DROP CONSTRAINT IF EXISTS group_slot_rule_check;
ALTER TABLE booking.group_slot_rule DROP COLUMN start_time, DROP COLUMN end_time;
