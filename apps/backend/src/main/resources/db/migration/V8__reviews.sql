-- Phase 3: reviews. One review per finished appointment, left by the client through the link in the review request email.
CREATE TABLE booking.review (
    id                   uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    appointment_id       uuid         NOT NULL UNIQUE REFERENCES booking.appointment (id),
    rating               integer      NOT NULL CHECK (rating BETWEEN 1 AND 5),
    comment              text,
    -- Copies, so the public list needs no joins and keeps reading well if the appointment or client changes later.
    author_name          varchar(80)  NOT NULL,
    client_name          varchar(120) NOT NULL,
    service_name         varchar(120) NOT NULL,
    appointment_start_at timestamptz  NOT NULL,
    created_at           timestamptz  NOT NULL DEFAULT now(),
    hidden               boolean      NOT NULL DEFAULT false,
    owner_reply          text,
    owner_replied_at     timestamptz
);

CREATE INDEX review_created_idx ON booking.review (created_at DESC);

ALTER TABLE booking.notification_settings ADD COLUMN review_request_enabled boolean NOT NULL DEFAULT true;
