-- Part 2 of the booking-links refactor: surveys, agreed price, payment modes and manual payment instructions,
-- per-client prices and the texts of the confirmation email. Old migrations are untouched and no data is deleted.
-- Nothing here names a group of clients: all of it is data.

-- ---------------------------------------------------------------------------------------------------------
-- Surveys: reusable sets of questions the client answers while booking.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.survey (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name       varchar(120) NOT NULL,
    intro      text,
    position   varchar(16)  NOT NULL DEFAULT 'AFTER_TIME' CHECK (position IN ('BEFORE_TIME', 'AFTER_TIME')),
    active     boolean      NOT NULL DEFAULT true,
    created_at timestamptz  NOT NULL DEFAULT now()
);

-- A question that already has answers is only deactivated, never deleted: answers copy its label, so history survives anyway.
CREATE TABLE booking.survey_question (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    survey_id             uuid         NOT NULL REFERENCES booking.survey (id) ON DELETE CASCADE,
    label                 varchar(300) NOT NULL,
    help_text             text,
    type                  varchar(16)  NOT NULL
        CHECK (type IN ('SHORT_TEXT', 'LONG_TEXT', 'SINGLE_CHOICE', 'MULTIPLE_CHOICE', 'YES_NO', 'NUMBER', 'DATE')),
    options               jsonb        NOT NULL DEFAULT '[]'::jsonb,
    required              boolean      NOT NULL DEFAULT false,
    sort_order            integer      NOT NULL DEFAULT 0,
    active                boolean      NOT NULL DEFAULT true,
    show_if_question_id   uuid         REFERENCES booking.survey_question (id) ON DELETE SET NULL,
    show_if_answer        varchar(300)
);

CREATE INDEX survey_question_survey_idx ON booking.survey_question (survey_id, sort_order);

-- ---------------------------------------------------------------------------------------------------------
-- Business-level defaults of the new rules (groups, links and clients override them).
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.business_settings
    ADD COLUMN ask_agreed_price           boolean NOT NULL DEFAULT false,
    ADD COLUMN survey_id                  uuid    REFERENCES booking.survey (id),
    ADD COLUMN payment_modes              text[]  NOT NULL DEFAULT ARRAY['ONLINE']::text[]
        CHECK (cardinality(payment_modes) > 0 AND payment_modes <@ ARRAY['ONLINE', 'MANUAL']::text[]),
    ADD COLUMN manual_payment_instructions text,
    ADD COLUMN confirmation_message       text,
    ADD COLUMN welcome_message            text;

-- ---------------------------------------------------------------------------------------------------------
-- Groups and links: nullable rule columns, null = inherit. survey_id null with no_survey = true is an explicit "no survey".
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.client_group
    ADD COLUMN ask_agreed_price           boolean,
    ADD COLUMN survey_id                  uuid    REFERENCES booking.survey (id),
    ADD COLUMN no_survey                  boolean,
    ADD COLUMN payment_modes              text[]
        CHECK (payment_modes IS NULL OR (cardinality(payment_modes) > 0 AND payment_modes <@ ARRAY['ONLINE', 'MANUAL']::text[])),
    ADD COLUMN manual_payment_instructions text,
    ADD COLUMN confirmation_message       text,
    ADD COLUMN welcome_message            text;

ALTER TABLE booking.booking_link
    ADD COLUMN ask_agreed_price           boolean,
    ADD COLUMN survey_id                  uuid    REFERENCES booking.survey (id),
    ADD COLUMN no_survey                  boolean,
    ADD COLUMN payment_modes              text[]
        CHECK (payment_modes IS NULL OR (cardinality(payment_modes) > 0 AND payment_modes <@ ARRAY['ONLINE', 'MANUAL']::text[])),
    ADD COLUMN manual_payment_instructions text,
    ADD COLUMN confirmation_message       text,
    ADD COLUMN welcome_message            text;

-- ---------------------------------------------------------------------------------------------------------
-- Clients: the rest of the client level of the rule chain, and her own price for a service.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.client
    ADD COLUMN deposit_cents    integer CHECK (deposit_cents >= 0),
    ADD COLUMN ask_agreed_price boolean,
    ADD COLUMN survey_id        uuid    REFERENCES booking.survey (id),
    ADD COLUMN no_survey        boolean,
    ADD COLUMN payment_modes    text[]
        CHECK (payment_modes IS NULL OR (cardinality(payment_modes) > 0 AND payment_modes <@ ARRAY['ONLINE', 'MANUAL']::text[]));

-- Her own price (and optionally deposit) for a service: it wins over the group price, which wins over the catalog price.
CREATE TABLE booking.client_service_price (
    client_id     uuid    NOT NULL REFERENCES booking.client (id) ON DELETE CASCADE,
    service_id    uuid    NOT NULL REFERENCES booking.service (id),
    price_cents   integer NOT NULL CHECK (price_cents >= 0),
    deposit_cents integer CHECK (deposit_cents >= 0),
    PRIMARY KEY (client_id, service_id)
);

-- ---------------------------------------------------------------------------------------------------------
-- Appointments: the agreed price, the survey answers (label and type copied at booking time) and how it is paid.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.appointment
    ADD COLUMN agreed_price_cents integer CHECK (agreed_price_cents >= 0),
    ADD COLUMN answers            jsonb,
    ADD COLUMN payment_mode       varchar(16) CHECK (payment_mode IN ('ONLINE', 'MANUAL'));

-- ---------------------------------------------------------------------------------------------------------
-- Queued messages carry a copy of what the email needs (they are sent later, from this copy).
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.notification
    ADD COLUMN link_name                   varchar(120),
    ADD COLUMN show_prices                 boolean NOT NULL DEFAULT true,
    ADD COLUMN agreed_price_cents          integer,
    ADD COLUMN payment_mode                varchar(16),
    ADD COLUMN manual_payment_instructions text,
    ADD COLUMN answers_summary             text,
    ADD COLUMN confirmation_message        text,
    ADD COLUMN welcome_message             text,
    ADD COLUMN first_booking               boolean NOT NULL DEFAULT false;
