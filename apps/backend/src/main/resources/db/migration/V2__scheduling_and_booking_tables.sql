-- Phase 1 data model. Every instant is timestamptz (stored in UTC); working hours are wall-clock times
-- in the business time zone (booking.business_settings.time_zone).

-- btree_gist lets the exclusion constraints below mix equality on plain columns with range overlap.
-- Supabase keeps extensions in the "extensions" schema; the schema is created here for plain Postgres.
CREATE SCHEMA IF NOT EXISTS extensions;
CREATE EXTENSION IF NOT EXISTS btree_gist WITH SCHEMA extensions;

CREATE TABLE booking.business_settings (
    id                          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    singleton                   boolean      NOT NULL DEFAULT true UNIQUE CHECK (singleton),
    business_name               varchar(120) NOT NULL DEFAULT 'Miss Laura',
    time_zone                   varchar(64)  NOT NULL DEFAULT 'Europe/Warsaw',
    slot_interval_minutes       integer      NOT NULL DEFAULT 15 CHECK (slot_interval_minutes BETWEEN 5 AND 240),
    min_notice_minutes          integer      NOT NULL DEFAULT 720 CHECK (min_notice_minutes >= 0),
    max_advance_days            integer      NOT NULL DEFAULT 60 CHECK (max_advance_days BETWEEN 1 AND 730),
    buffer_minutes              integer      NOT NULL DEFAULT 0 CHECK (buffer_minutes >= 0),
    cancellation_notice_hours   integer      NOT NULL DEFAULT 24 CHECK (cancellation_notice_hours >= 0),
    booking_intro               text,
    contact_phone               varchar(40),
    instagram_handle            varchar(80),
    created_at                  timestamptz  NOT NULL DEFAULT now()
);

INSERT INTO booking.business_settings (business_name) VALUES ('Miss Laura');

CREATE TABLE booking.service (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name             varchar(120) NOT NULL,
    slug             varchar(80)  NOT NULL UNIQUE,
    description      text,
    duration_minutes integer      NOT NULL CHECK (duration_minutes > 0),
    price_cents      integer      NOT NULL DEFAULT 0 CHECK (price_cents >= 0),
    currency         varchar(3)   NOT NULL DEFAULT 'PLN',
    color            varchar(7)   NOT NULL DEFAULT '#c2410c',
    active           boolean      NOT NULL DEFAULT true,
    sort_order       integer      NOT NULL DEFAULT 0,
    created_at       timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE booking.weekly_hours (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    day_of_week smallint    NOT NULL CHECK (day_of_week BETWEEN 1 AND 7),
    start_time  time        NOT NULL,
    end_time    time        NOT NULL,
    created_at  timestamptz NOT NULL DEFAULT now(),
    CHECK (end_time > start_time),
    -- No overlapping ranges on the same day (minutes since midnight, end exclusive).
    CONSTRAINT weekly_hours_no_overlap EXCLUDE USING gist (
        day_of_week WITH =,
        int4range(
            (extract(hour from start_time) * 60 + extract(minute from start_time))::int,
            (extract(hour from end_time) * 60 + extract(minute from end_time))::int
        ) WITH &&
    )
);

CREATE TABLE booking.time_block (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    start_at   timestamptz  NOT NULL,
    end_at     timestamptz  NOT NULL,
    reason     varchar(200),
    created_at timestamptz  NOT NULL DEFAULT now(),
    CHECK (end_at > start_at)
);

CREATE INDEX time_block_range_idx ON booking.time_block (start_at, end_at);

CREATE TABLE booking.client (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    full_name  varchar(160) NOT NULL,
    phone      varchar(40),
    email      varchar(200),
    instagram  varchar(80),
    notes      text,
    created_at timestamptz  NOT NULL DEFAULT now()
);

CREATE INDEX client_phone_idx ON booking.client (phone);
CREATE INDEX client_email_idx ON booking.client (lower(email));

CREATE TABLE booking.appointment (
    id            uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    service_id    uuid         NOT NULL REFERENCES booking.service (id),
    client_id     uuid         NOT NULL REFERENCES booking.client (id),
    start_at      timestamptz  NOT NULL,
    end_at        timestamptz  NOT NULL,
    status        varchar(16)  NOT NULL DEFAULT 'CONFIRMED'
                  CHECK (status IN ('CONFIRMED', 'CANCELLED', 'COMPLETED', 'NO_SHOW')),
    price_cents   integer      NOT NULL DEFAULT 0 CHECK (price_cents >= 0),
    service_name  varchar(120) NOT NULL,
    client_notes  text,
    owner_notes   text,
    cancel_token  varchar(64)  NOT NULL UNIQUE,
    source        varchar(16)  NOT NULL DEFAULT 'PUBLIC' CHECK (source IN ('PUBLIC', 'OWNER')),
    cancelled_at  timestamptz,
    created_at    timestamptz  NOT NULL DEFAULT now(),
    CHECK (end_at > start_at),
    -- The database refuses a double booking even if two requests race past the application check.
    CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
        tstzrange(start_at, end_at) WITH &&
    ) WHERE (status = 'CONFIRMED')
);

CREATE INDEX appointment_start_idx ON booking.appointment (start_at);
CREATE INDEX appointment_client_idx ON booking.appointment (client_id);
CREATE INDEX appointment_service_idx ON booking.appointment (service_id);
