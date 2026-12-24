-- Part 3 of the booking-links refactor: services done per appointment, marketing consent and saved segments.
-- Old migrations are untouched and no data is deleted. Nothing here names a group of clients: all of it is data.

-- ---------------------------------------------------------------------------------------------------------
-- Services done: the services recorded on an appointment after (or while) the client and the owner agree them.
-- appointment.service_id stays as the service chosen at booking time. Name, duration and price are copies, so history
-- survives catalog edits; the owner may edit the price. A service is attached to an appointment at most once.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.appointment_service (
    id               uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    appointment_id   uuid         NOT NULL REFERENCES booking.appointment (id) ON DELETE CASCADE,
    service_id       uuid         NOT NULL REFERENCES booking.service (id),
    service_name     varchar(120) NOT NULL,
    price_cents      integer      NOT NULL CHECK (price_cents >= 0),
    duration_minutes integer      NOT NULL CHECK (duration_minutes > 0),
    created_at       timestamptz  NOT NULL DEFAULT now(),
    UNIQUE (appointment_id, service_id)
);

CREATE INDEX appointment_service_service_idx ON booking.appointment_service (service_id);

-- Best effort for what already happened: a completed appointment that had a service counts that service as done,
-- at the price it was booked for. Totals do not change (an agreed price still wins).
INSERT INTO booking.appointment_service (appointment_id, service_id, service_name, price_cents, duration_minutes, created_at)
SELECT a.id, a.service_id, coalesce(a.service_name, s.name), a.price_cents,
       greatest(1, round(extract(epoch FROM (a.end_at - a.start_at)) / 60)::integer), a.created_at
FROM booking.appointment a
JOIN booking.service s ON s.id = a.service_id
WHERE a.status = 'COMPLETED' AND a.service_id IS NOT NULL;

-- ---------------------------------------------------------------------------------------------------------
-- Marketing consent (EU / GDPR): optional, unticked by default, recorded with when and how it was given.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.client
    ADD COLUMN marketing_consent        boolean     NOT NULL DEFAULT false,
    ADD COLUMN marketing_consent_at     timestamptz,
    ADD COLUMN marketing_consent_source varchar(16) CHECK (marketing_consent_source IN ('BOOKING_FORM', 'IN_PERSON')),
    ADD CONSTRAINT client_marketing_consent_recorded
        CHECK (marketing_consent = (marketing_consent_at IS NOT NULL));

-- ---------------------------------------------------------------------------------------------------------
-- Segments: saved filters of the Clients page, with their live count computed on demand.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.client_segment (
    id                 uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name               varchar(120) NOT NULL,
    service_match      varchar(8)   NOT NULL DEFAULT 'ANY' CHECK (service_match IN ('ANY', 'ALL')),
    group_id           uuid         REFERENCES booking.client_group (id) ON DELETE SET NULL,
    last_visit_before  date,
    last_visit_after   date,
    not_seen_months    integer      CHECK (not_seen_months > 0),
    min_visits         integer      CHECK (min_visits >= 0),
    max_visits         integer      CHECK (max_visits >= 0),
    marketing_consent  boolean,
    created_at         timestamptz  NOT NULL DEFAULT now()
);

CREATE TABLE booking.client_segment_service (
    segment_id uuid NOT NULL REFERENCES booking.client_segment (id) ON DELETE CASCADE,
    service_id uuid NOT NULL REFERENCES booking.service (id) ON DELETE CASCADE,
    PRIMARY KEY (segment_id, service_id)
);
