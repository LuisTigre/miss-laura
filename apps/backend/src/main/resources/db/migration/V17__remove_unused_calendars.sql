-- Every group books into the owner's one agenda. Calendars that no group and no appointment uses are removed; time off
-- set on such a calendar blocked nothing and goes with it. The first active calendar always stays.
DELETE FROM booking.calendar c
WHERE NOT EXISTS (SELECT 1 FROM booking.client_group g WHERE g.calendar_id = c.id)
  AND NOT EXISTS (SELECT 1 FROM booking.appointment a WHERE a.calendar_id = c.id)
  AND c.id <> (SELECT id FROM booking.calendar ORDER BY active DESC, sort_order, name LIMIT 1);
