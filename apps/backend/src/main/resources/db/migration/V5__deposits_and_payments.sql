-- Phase 3a: deposits and online payments.
ALTER TABLE booking.service ADD COLUMN deposit_cents integer NOT NULL DEFAULT 0 CHECK (deposit_cents >= 0);
ALTER TABLE booking.service ADD CONSTRAINT service_deposit_within_price CHECK (deposit_cents <= price_cents);

-- What was asked and what has been paid, kept on the appointment itself.
ALTER TABLE booking.appointment ADD COLUMN deposit_cents integer NOT NULL DEFAULT 0 CHECK (deposit_cents >= 0);
ALTER TABLE booking.appointment ADD COLUMN paid_cents integer NOT NULL DEFAULT 0 CHECK (paid_cents >= 0);
-- Set only while the appointment waits for its deposit: the slot is held until then.
ALTER TABLE booking.appointment ADD COLUMN payment_expires_at timestamptz;

ALTER TABLE booking.appointment DROP CONSTRAINT appointment_status_check;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_status_check
    CHECK (status IN ('AWAITING_PAYMENT', 'CONFIRMED', 'CANCELLED', 'COMPLETED', 'NO_SHOW'));

-- A slot waiting for its deposit is held just like a confirmed one.
ALTER TABLE booking.appointment DROP CONSTRAINT appointment_no_double_booking;
ALTER TABLE booking.appointment ADD CONSTRAINT appointment_no_double_booking EXCLUDE USING gist (
    tstzrange(start_at, guard_end_at) WITH &&
) WHERE (status IN ('CONFIRMED', 'AWAITING_PAYMENT'));

CREATE TABLE booking.payment (
    id                  uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    appointment_id      uuid         NOT NULL REFERENCES booking.appointment (id),
    provider            varchar(16)  NOT NULL CHECK (provider IN ('STRIPE', 'MANUAL')),
    provider_session_id varchar(200) UNIQUE,
    amount_cents        integer      NOT NULL CHECK (amount_cents > 0),
    currency            varchar(3)   NOT NULL,
    -- REFUND_DUE: the client paid after the held slot was released and it could not be restored.
    status              varchar(16)  NOT NULL CHECK (status IN ('CREATED', 'PAID', 'EXPIRED', 'REFUND_DUE')),
    checkout_url        text,
    created_at          timestamptz  NOT NULL DEFAULT now(),
    paid_at             timestamptz
);

CREATE INDEX payment_appointment_idx ON booking.payment (appointment_id);

-- Queued messages remember the deposit so emails can mention it.
ALTER TABLE booking.notification ADD COLUMN deposit_cents integer NOT NULL DEFAULT 0;
ALTER TABLE booking.notification ADD COLUMN paid_cents integer NOT NULL DEFAULT 0;
