-- Part 4 of the booking-links refactor: the loyalty (points) program.
-- Old migrations are untouched and no data is deleted. The program is OFF by default and nothing here names a group
-- of clients: group terms are rows keyed by group id.

-- ---------------------------------------------------------------------------------------------------------
-- Business-wide rules (one row). Switched off until the owner turns it on.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.loyalty_settings (
    id                        uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    singleton                 boolean       NOT NULL DEFAULT true UNIQUE CHECK (singleton),
    enabled                   boolean       NOT NULL DEFAULT false,
    earn_mode                 varchar(16)   NOT NULL DEFAULT 'PER_VISIT' CHECK (earn_mode IN ('PER_VISIT', 'PER_AMOUNT')),
    earn_rate                 numeric(8, 2) NOT NULL DEFAULT 10 CHECK (earn_rate >= 0),
    points_expire_after_months integer      CHECK (points_expire_after_months > 0),
    welcome_points            integer       NOT NULL DEFAULT 0 CHECK (welcome_points >= 0),
    birthday_points           integer       CHECK (birthday_points >= 0),
    updated_at                timestamptz   NOT NULL DEFAULT now()
);

INSERT INTO booking.loyalty_settings (singleton) VALUES (true);

-- What one client group changes: opt out, earn faster or slower, or use its own mode and rate (null = inherit).
CREATE TABLE booking.loyalty_group_setting (
    group_id   uuid PRIMARY KEY REFERENCES booking.client_group (id) ON DELETE CASCADE,
    opted_out  boolean       NOT NULL DEFAULT false,
    multiplier numeric(4, 2) NOT NULL DEFAULT 1 CHECK (multiplier >= 0 AND multiplier <= 10),
    earn_mode  varchar(16)   CHECK (earn_mode IN ('PER_VISIT', 'PER_AMOUNT')),
    earn_rate  numeric(8, 2) CHECK (earn_rate >= 0)
);

-- ---------------------------------------------------------------------------------------------------------
-- Rewards the owner defines. Never deleted (the ledger refers to them), only switched off.
-- reward_value: cents for DISCOUNT_AMOUNT, percent for DISCOUNT_PERCENT, unused for FREE_SERVICE.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.loyalty_reward (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    name        varchar(120) NOT NULL,
    points_cost integer      NOT NULL CHECK (points_cost > 0),
    type        varchar(20)  NOT NULL CHECK (type IN ('DISCOUNT_AMOUNT', 'DISCOUNT_PERCENT', 'FREE_SERVICE')),
    service_id  uuid         REFERENCES booking.service (id),
    reward_value integer     CHECK (reward_value > 0),
    active      boolean      NOT NULL DEFAULT true,
    sort_order  integer      NOT NULL DEFAULT 0,
    created_at  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT loyalty_reward_shape CHECK (
        (type = 'FREE_SERVICE' AND service_id IS NOT NULL)
        OR (type = 'DISCOUNT_AMOUNT' AND reward_value IS NOT NULL)
        OR (type = 'DISCOUNT_PERCENT' AND reward_value IS NOT NULL AND reward_value <= 100))
);

-- ---------------------------------------------------------------------------------------------------------
-- The points ledger: append only, the balance is the sum. A mistake is undone by a REVERSED line that names the line it
-- undoes (reverses_id); a line can be reversed once. The id is ordered, which is the order of events.
-- ---------------------------------------------------------------------------------------------------------
CREATE TABLE booking.loyalty_ledger (
    id             bigint GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    client_id      uuid         NOT NULL REFERENCES booking.client (id),
    points         integer      NOT NULL CHECK (points <> 0),
    reason         varchar(20)  NOT NULL CHECK (reason IN
                   ('EARNED', 'WELCOME', 'BIRTHDAY', 'REDEEMED', 'EXPIRED', 'MANUAL_ADJUSTMENT', 'REVERSED')),
    appointment_id uuid         REFERENCES booking.appointment (id),
    reward_id      uuid         REFERENCES booking.loyalty_reward (id),
    note           varchar(300),
    created_at     timestamptz  NOT NULL DEFAULT now(),
    created_by     varchar(200) NOT NULL,
    reverses_id    bigint       REFERENCES booking.loyalty_ledger (id),
    CONSTRAINT loyalty_ledger_sign CHECK (
        (reason IN ('EARNED', 'WELCOME', 'BIRTHDAY') AND points > 0)
        OR (reason IN ('REDEEMED', 'EXPIRED') AND points < 0)
        OR reason IN ('MANUAL_ADJUSTMENT', 'REVERSED')),
    CONSTRAINT loyalty_ledger_reversal CHECK ((reason = 'REVERSED') = (reverses_id IS NOT NULL))
);

CREATE INDEX loyalty_ledger_client_idx ON booking.loyalty_ledger (client_id, id);
CREATE INDEX loyalty_ledger_appointment_idx ON booking.loyalty_ledger (appointment_id) WHERE appointment_id IS NOT NULL;
CREATE UNIQUE INDEX loyalty_ledger_reversed_once_idx ON booking.loyalty_ledger (reverses_id) WHERE reverses_id IS NOT NULL;

CREATE FUNCTION booking.loyalty_ledger_append_only() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'The loyalty ledger is append only: add a reversing line instead of changing or deleting one.';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER loyalty_ledger_no_change
    BEFORE UPDATE OR DELETE ON booking.loyalty_ledger
    FOR EACH ROW EXECUTE FUNCTION booking.loyalty_ledger_append_only();

-- ---------------------------------------------------------------------------------------------------------
-- Birthday: day and month only, no year, optional. Used for nothing but birthday points.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.client
    ADD COLUMN birthday_month smallint CHECK (birthday_month BETWEEN 1 AND 12),
    ADD COLUMN birthday_day   smallint CHECK (birthday_day BETWEEN 1 AND 31),
    ADD CONSTRAINT client_birthday_complete CHECK ((birthday_month IS NULL) = (birthday_day IS NULL)),
    ADD CONSTRAINT client_birthday_real_date CHECK (
        birthday_month IS NULL
        OR birthday_day <= CASE WHEN birthday_month = 2 THEN 29 WHEN birthday_month IN (4, 6, 9, 11) THEN 30 ELSE 31 END);

-- ---------------------------------------------------------------------------------------------------------
-- A reward used on an appointment: which one, what it cost and what it took off the total.
-- loyalty_visible: the booking came through an identity that proves who she is (her personal link, or the owner), or
-- through a contact match whose email was already on her record. Only then may a message show her points.
-- ---------------------------------------------------------------------------------------------------------
ALTER TABLE booking.appointment
    ADD COLUMN loyalty_reward_id      uuid REFERENCES booking.loyalty_reward (id),
    ADD COLUMN loyalty_reward_name    varchar(120),
    ADD COLUMN loyalty_points_spent   integer CHECK (loyalty_points_spent > 0),
    ADD COLUMN loyalty_discount_cents integer NOT NULL DEFAULT 0 CHECK (loyalty_discount_cents >= 0),
    ADD COLUMN loyalty_visible        boolean NOT NULL DEFAULT false;

-- The queued message remembers whether it may show points; the balance itself is read when it is sent.
ALTER TABLE booking.notification ADD COLUMN loyalty_eligible boolean NOT NULL DEFAULT false;

-- Saved segments can filter by points balance.
ALTER TABLE booking.client_segment
    ADD COLUMN min_points integer,
    ADD COLUMN max_points integer;
