-- The business books only on the time slots the owner sets: every service now uses them.
-- Open windows are kept in the database, unused, and nothing is deleted.
UPDATE booking.service SET scheduling_mode = 'FIXED_SLOTS' WHERE scheduling_mode <> 'FIXED_SLOTS';
