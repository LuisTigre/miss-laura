-- Part 1 of the booking-links refactor: calendars, client groups, booking links, fixed slots and open windows.
-- Nothing here names a group of clients: groups are data. Old migrations are untouched and no data is deleted.
-- weekly_hours stays in place (no longer used) until a later cleanup migration.

-- ---------------------------------------------------------------------------------------------------------
-- Calendars: a person or team that can take one appointment at a time. Occupancy is per calendar.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.calendar (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       varchar(120) NOT NULL,
    color      varchar(7)   NOT NULL DEFAULT '#c2410c',
    active     boolean      NOT NULL DEFAULT true,
    sort_order integer      NOT NULL DEFAULT 0,
    created_at timestamptz  NOT NULL DEFAULT now()
);

-- ---------------------------------------------------------------------------------------------------------
-- Service catalog: how a service picks its start times. New services start with fixed slots.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.service
    ADD COLUMN scheduling_mode varchar(16) NOT NULL DEFAULT 'FIXED_SLOTS'
        CHECK (scheduling_mode IN ('FIXED_SLOTS', 'FLEXIBLE'));

-- Existing services keep booking on the slot grid inside working hours, exactly as before.
UPDATE booking.service SET scheduling_mode = 'FLEXIBLE';

-- ---------------------------------------------------------------------------------------------------------
-- Business-level defaults of the rules that groups, links and clients can override.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.business_settings
    ADD COLUMN show_prices                 boolean     NOT NULL DEFAULT true,
    ADD COLUMN service_selection           varchar(16) NOT NULL DEFAULT 'TIME_ONLY'
        CHECK (service_selection IN ('CLIENT_CHOOSES', 'PRESET', 'TIME_ONLY')),
    ADD COLUMN default_service_id          uuid REFERENCES booking.service (id),
    ADD COLUMN time_only_duration_minutes  integer     NOT NULL DEFAULT 360 CHECK (time_only_duration_minutes > 0);

-- ---------------------------------------------------------------------------------------------------------
-- Client groups. Rule columns are nullable: null means "inherit from the level above".
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.client_group (
    id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name                        varchar(120) NOT NULL,
    slug                        varchar(80)  NOT NULL UNIQUE,
    color                       varchar(7)   NOT NULL DEFAULT '#c2410c',
    description                 text,
    priority                    integer      NOT NULL DEFAULT 0,
    active                      boolean      NOT NULL DEFAULT true,
    sort_order                  integer      NOT NULL DEFAULT 0,
    calendar_id                 uuid         NOT NULL REFERENCES booking.calendar (id),
    show_prices                 boolean,
    min_notice_minutes          integer      CHECK (min_notice_minutes >= 0),
    max_advance_days            integer      CHECK (max_advance_days BETWEEN 1 AND 730),
    cancellation_notice_hours   integer      CHECK (cancellation_notice_hours >= 0),
    buffer_minutes              integer      CHECK (buffer_minutes >= 0),
    service_selection           varchar(16)  CHECK (service_selection IN ('CLIENT_CHOOSES', 'PRESET', 'TIME_ONLY')),
    default_service_id          uuid         REFERENCES booking.service (id),
    time_only_duration_minutes  integer      CHECK (time_only_duration_minutes > 0),
    created_at                  timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX client_group_calendar_idx ON booking.client_group (calendar_id);

-- Which services a group can book, and at what price. A null price means "the catalog price".
CREATE TABLE booking.group_service (
    group_id      uuid    NOT NULL REFERENCES booking.client_group (id) ON DELETE CASCADE,
    service_id    uuid    NOT NULL REFERENCES booking.service (id),
    price_cents   integer CHECK (price_cents >= 0),
    deposit_cents integer CHECK (deposit_cents >= 0),
    sort_order    integer NOT NULL DEFAULT 0,
    PRIMARY KEY (group_id, service_id)
);

-- ---------------------------------------------------------------------------------------------------------
-- Clients: their group, a way to stop online booking, and their own rule overrides (the client level).
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.client
    ADD COLUMN group_id                   uuid REFERENCES booking.client_group (id) ON DELETE SET NULL,
    ADD COLUMN booking_blocked            boolean     NOT NULL DEFAULT false,
    ADD COLUMN show_prices                boolean,
    ADD COLUMN min_notice_minutes         integer     CHECK (min_notice_minutes >= 0),
    ADD COLUMN max_advance_days           integer     CHECK (max_advance_days BETWEEN 1 AND 730),
    ADD COLUMN cancellation_notice_hours  integer     CHECK (cancellation_notice_hours >= 0),
    ADD COLUMN service_selection          varchar(16) CHECK (service_selection IN ('CLIENT_CHOOSES', 'PRESET', 'TIME_ONLY')),
    ADD COLUMN default_service_id         uuid        REFERENCES booking.service (id);

CREATE INDEX client_group_id_idx ON booking.client (group_id);

-- ---------------------------------------------------------------------------------------------------------
-- Booking links: what she shares. The same nullable rule columns as the group, so one link can make an exception.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.booking_link (
    id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id                    uuid         NOT NULL REFERENCES booking.client_group (id),
    name                        varchar(120) NOT NULL,
    slug                        varchar(120) NOT NULL UNIQUE,
    -- The random, unguessable tail of the slug (the owner edits only the readable part before it); null for legacy links.
    slug_suffix                 varchar(12),
    description                 text,
    listed                      boolean      NOT NULL DEFAULT false,
    active                      boolean      NOT NULL DEFAULT true,
    sort_order                  integer      NOT NULL DEFAULT 0,
    show_prices                 boolean,
    min_notice_minutes          integer      CHECK (min_notice_minutes >= 0),
    max_advance_days            integer      CHECK (max_advance_days BETWEEN 1 AND 730),
    cancellation_notice_hours   integer      CHECK (cancellation_notice_hours >= 0),
    buffer_minutes              integer      CHECK (buffer_minutes >= 0),
    service_selection           varchar(16)  CHECK (service_selection IN ('CLIENT_CHOOSES', 'PRESET', 'TIME_ONLY')),
    default_service_id          uuid         REFERENCES booking.service (id),
    time_only_duration_minutes  integer      CHECK (time_only_duration_minutes > 0),
    -- Access: expiry, revoking, a booking limit, and personal links tied to one client.
    expires_at                  timestamptz,
    max_bookings                integer      CHECK (max_bookings > 0),
    bookings_count              integer      NOT NULL DEFAULT 0 CHECK (bookings_count >= 0),
    revoked_at                  timestamptz,
    client_id                   uuid         REFERENCES booking.client (id) ON DELETE SET NULL,
    replaced_by_link_id         uuid         REFERENCES booking.booking_link (id) ON DELETE SET NULL,
    note                        text,
    created_at                  timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX booking_link_group_idx ON booking.booking_link (group_id);
CREATE INDEX booking_link_client_idx ON booking.booking_link (client_id);

-- Optional restriction of the services a link offers. Empty means "all services of the group".
CREATE TABLE booking.booking_link_service (
    link_id    uuid NOT NULL REFERENCES booking.booking_link (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES booking.service (id),
    PRIMARY KEY (link_id, service_id)
);

-- Start times a personal link adds for one date (for example "Saturday 14:00 only for Ama").
CREATE TABLE booking.booking_link_start_times (
    link_id    uuid   NOT NULL REFERENCES booking.booking_link (id) ON DELETE CASCADE,
    slot_date  date   NOT NULL,
    start_times time[] NOT NULL,
    PRIMARY KEY (link_id, slot_date)
);

-- ---------------------------------------------------------------------------------------------------------
-- Fixed slots, open windows for flexible services, and date overrides. All per client group.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.slot_template (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id    uuid     NOT NULL REFERENCES booking.client_group (id) ON DELETE CASCADE,
    day_of_week smallint NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  time     NOT NULL,
    UNIQUE (group_id, day_of_week, start_time)
);

CREATE TABLE booking.open_window (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    group_id    uuid     NOT NULL REFERENCES booking.client_group (id) ON DELETE CASCADE,
    day_of_week smallint NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  time     NOT NULL,
    end_time    time     NOT NULL,
    CHECK (end_time > start_time),
    CONSTRAINT open_window_no_overlap EXCLUDE USING gist (
        group_id WITH =,
        day_of_week WITH =,
        int4range(
            (extract(hour from start_time) * 60 + extract(minute from start_time))::int,
            (extract(hour from end_time) * 60 + extract(minute from end_time))::int
        ) WITH &&
    )
);

-- group_id null: the override applies to every group. A closed date also closes that day's open windows.
CREATE TABLE booking.slot_override (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    override_date date    NOT NULL,
    group_id      uuid    REFERENCES booking.client_group (id) ON DELETE CASCADE,
    closed        boolean NOT NULL DEFAULT false,
    start_times   time[]  NOT NULL DEFAULT '{}',
    created_at    timestamptz NOT NULL DEFAULT now(),
    CHECK (closed OR cardinality(start_times) > 0)
);

CREATE UNIQUE INDEX slot_override_group_date_idx ON booking.slot_override (override_date, group_id) WHERE group_id IS NOT NULL;
CREATE UNIQUE INDEX slot_override_all_date_idx ON booking.slot_override (override_date) WHERE group_id IS NULL;

-- Time off: calendar_id null closes the whole business; set, only that calendar is off.
ALTER TABLE booking.time_block ADD COLUMN calendar_id uuid REFERENCES booking.calendar (id) ON DELETE CASCADE;

-- ---------------------------------------------------------------------------------------------------------
-- Appointments: calendar, group and link are copied at booking time. A time-only booking has no service yet.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.appointment ALTER COLUMN service_id DROP NOT NULL;
ALTER TABLE booking.appointment ALTER COLUMN service_name DROP NOT NULL;
ALTER TABLE booking.appointment
    ADD COLUMN calendar_id     uuid REFERENCES booking.calendar (id),
    ADD COLUMN group_id        uuid REFERENCES booking.client_group (id) ON DELETE SET NULL,
    ADD COLUMN booking_link_id uuid REFERENCES booking.booking_link (id) ON DELETE SET NULL;

-- ---------------------------------------------------------------------------------------------------------
-- Migrating the existing data: one calendar, one group "Default" with every service, one link per service.
-- ---------------------------------------------------------------------------------------------------------
INSERT INTO booking.calendar (name)
SELECT COALESCE((SELECT business_name FROM booking.business_settings ORDER BY created_at LIMIT 1), 'Miss Laura');

INSERT INTO booking.client_group (name, slug, calendar_id)
SELECT 'Default', 'default', (SELECT id FROM booking.calendar ORDER BY created_at LIMIT 1);

INSERT INTO booking.group_service (group_id, service_id, sort_order)
SELECT (SELECT id FROM booking.client_group WHERE slug = 'default'), s.id, s.sort_order
FROM booking.service s;

-- The link of a service reuses the service slug, so links already shared keep working, and books that service.
INSERT INTO booking.booking_link (group_id, name, slug, description, listed, active, sort_order, service_selection, default_service_id)
SELECT (SELECT id FROM booking.client_group WHERE slug = 'default'), s.name, s.slug, s.description, false, s.active,
       s.sort_order, 'PRESET', s.id
FROM booking.service s;

-- Every range start becomes a fixed slot, every range an open window (best effort).
INSERT INTO booking.slot_template (group_id, day_of_week, start_time)
SELECT DISTINCT (SELECT id FROM booking.client_group WHERE slug = 'default'), w.day_of_week, w.start_time
FROM booking.weekly_hours w;

INSERT INTO booking.open_window (group_id, day_of_week, start_time, end_time)
SELECT (SELECT id FROM booking.client_group WHERE slug = 'default'), w.day_of_week, w.start_time, w.end_time
FROM booking.weekly_hours w;

UPDATE booking.appointment a
SET calendar_id     = (SELECT id FROM booking.calendar ORDER BY created_at LIMIT 1),
    group_id        = (SELECT id FROM booking.client_group WHERE slug = 'default'),
    booking_link_id = (SELECT l.id FROM booking.booking_link l WHERE l.default_service_id = a.service_id);

ALTER TABLE booking.appointment ALTER COLUMN calendar_id SET NOT NULL;
CREATE INDEX appointment_calendar_idx ON booking.appointment (calendar_id, start_at);

UPDATE booking.client c
SET group_id = (SELECT id FROM booking.client_group WHERE slug = 'default')
WHERE EXISTS (SELECT 1 FROM booking.appointment a WHERE a.client_id = c.id);

-- ---------------------------------------------------------------------------------------------------------
-- The double-booking guard is per calendar: two appointments at the same time are allowed only on different calendars.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.appointment DROP CONSTRAINT appointment_no_double_booking;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
    calendar_id WITH =,
    tstzrange(start_at, guard_end_at) WITH &&
) WHERE (status IN ('CONFIRMED', 'AWAITING_PAYMENT'));
