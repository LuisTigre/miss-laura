-- Phase 2: emails. Messages are queued here when something happens to an appointment and sent by a background job,
-- so a slow or down email provider never blocks or breaks a booking.
CREATE TABLE booking.notification_settings (
    id                    uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    singleton             boolean      NOT NULL DEFAULT true UNIQUE CHECK (singleton),
    owner_email           varchar(200),
    email_enabled         boolean      NOT NULL DEFAULT true,
    owner_copy_enabled    boolean      NOT NULL DEFAULT true,
    reminder_email_enabled boolean     NOT NULL DEFAULT true,
    reminder_hours        integer      NOT NULL DEFAULT 24 CHECK (reminder_hours BETWEEN 1 AND 168),
    updated_at            timestamptz  NOT NULL DEFAULT now()
);

INSERT INTO booking.notification_settings (singleton) VALUES (true);

CREATE TABLE booking.notification (
    id              uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    kind            varchar(40)  NOT NULL,
    channel         varchar(16)  NOT NULL,
    status          varchar(16)  NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'SENT', 'FAILED', 'SKIPPED', 'CANCELLED')),
    recipient       varchar(200),
    appointment_id  uuid         NOT NULL,
    send_at         timestamptz  NOT NULL,
    attempts        integer      NOT NULL DEFAULT 0,
    last_error      varchar(500),
    sent_at         timestamptz,
    created_at      timestamptz  NOT NULL DEFAULT now(),
    -- A copy of the appointment as it was when the message was queued.
    service_name    varchar(120) NOT NULL,
    start_at        timestamptz  NOT NULL,
    end_at          timestamptz  NOT NULL,
    price_cents     integer      NOT NULL DEFAULT 0,
    currency        varchar(3)   NOT NULL DEFAULT 'PLN',
    client_name     varchar(120) NOT NULL,
    client_phone    varchar(40),
    client_email    varchar(200),
    client_notes    text,
    cancel_token    varchar(64)  NOT NULL,
    booked_by_owner boolean      NOT NULL DEFAULT false
);

CREATE INDEX notification_due_idx ON booking.notification (status, send_at);
CREATE INDEX notification_appointment_idx ON booking.notification (appointment_id);
