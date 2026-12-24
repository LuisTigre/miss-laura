-- Multi-tenancy: one installation serves many businesses ("tenants"). Every row belongs to one business, and the
-- backend always reads and writes inside the business of the request. Everything that exists today becomes the first
-- business (Miss Laura), so nothing changes for her or for the links she has sent.

CREATE TABLE booking.tenant (
    id         uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    slug       varchar(60)  NOT NULL UNIQUE,
    name       varchar(160) NOT NULL,
    active     boolean      NOT NULL DEFAULT true,
    -- The first business: it keeps the old addresses (/book) and, for now, the only Google Calendar and Stripe set-up.
    legacy     boolean      NOT NULL DEFAULT false,
    created_at timestamptz  NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX tenant_one_legacy_idx ON booking.tenant (legacy) WHERE legacy;

INSERT INTO booking.tenant (slug, name, legacy)
SELECT 'misslaura', COALESCE((SELECT business_name FROM booking.business_settings ORDER BY created_at LIMIT 1), 'Miss Laura'), true;

-- Who runs a business: a Supabase user. One user runs one business.
CREATE TABLE booking.tenant_member (
    user_id    uuid         PRIMARY KEY,
    tenant_id  uuid         NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    email      varchar(255) NOT NULL,
    role       varchar(16)  NOT NULL DEFAULT 'OWNER' CHECK (role IN ('OWNER')),
    created_at timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX tenant_member_tenant_idx ON booking.tenant_member (tenant_id);

-- An invitation to run a business, sent by email; accepted by signing in with that email and the token.
CREATE TABLE booking.tenant_invite (
    id          uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    tenant_id   uuid         NOT NULL REFERENCES booking.tenant (id) ON DELETE CASCADE,
    email       varchar(255) NOT NULL,
    token       varchar(64)  NOT NULL UNIQUE,
    expires_at  timestamptz  NOT NULL,
    accepted_at timestamptz,
    accepted_by uuid,
    created_at  timestamptz  NOT NULL DEFAULT now()
);
CREATE INDEX tenant_invite_tenant_idx ON booking.tenant_invite (tenant_id);

-- Every table with rows of its own gets the business it belongs to. Collection tables (a link's services, a segment's
-- services) are only ever reached through their parent row, so they need none.
DO $$
DECLARE
    t text;
    legacy_id uuid := (SELECT id FROM booking.tenant WHERE legacy);
BEGIN
    FOREACH t IN ARRAY ARRAY[
        'appointment', 'appointment_service', 'booking_link', 'booking_link_start_times', 'business_settings', 'calendar',
        'calendar_event', 'client', 'client_group', 'client_segment', 'client_service_price', 'group_service',
        'group_slot_rule', 'loyalty_group_setting', 'loyalty_ledger', 'loyalty_reward', 'loyalty_settings', 'notification',
        'notification_settings', 'open_window', 'payment', 'review', 'service', 'slot_override', 'slot_template', 'survey',
        'survey_question', 'time_block']
    LOOP
        EXECUTE format('ALTER TABLE booking.%I ADD COLUMN tenant_id uuid', t);
        EXECUTE format('UPDATE booking.%I SET tenant_id = %L', t, legacy_id);
        EXECUTE format('ALTER TABLE booking.%I ALTER COLUMN tenant_id SET NOT NULL', t);
        EXECUTE format('ALTER TABLE booking.%I ADD CONSTRAINT %I FOREIGN KEY (tenant_id) REFERENCES booking.tenant (id) ON DELETE CASCADE',
                       t, t || '_tenant_fkey');
        EXECUTE format('CREATE INDEX %I ON booking.%I (tenant_id)', t || '_tenant_idx', t);
    END LOOP;
END $$;

-- What was unique for the whole installation is now unique per business. Booking link slugs, cancel tokens and payment
-- sessions stay unique everywhere: they are public addresses and keys on their own.
ALTER TABLE booking.business_settings DROP CONSTRAINT business_settings_singleton_key;
ALTER TABLE booking.business_settings ADD CONSTRAINT business_settings_one_per_tenant UNIQUE (tenant_id);
ALTER TABLE booking.loyalty_settings DROP CONSTRAINT loyalty_settings_singleton_key;
ALTER TABLE booking.loyalty_settings ADD CONSTRAINT loyalty_settings_one_per_tenant UNIQUE (tenant_id);
ALTER TABLE booking.notification_settings DROP CONSTRAINT notification_settings_singleton_key;
ALTER TABLE booking.notification_settings ADD CONSTRAINT notification_settings_one_per_tenant UNIQUE (tenant_id);

ALTER TABLE booking.service DROP CONSTRAINT service_slug_key;
ALTER TABLE booking.service ADD CONSTRAINT service_tenant_slug_key UNIQUE (tenant_id, slug);
ALTER TABLE booking.client_group DROP CONSTRAINT client_group_slug_key;
ALTER TABLE booking.client_group ADD CONSTRAINT client_group_tenant_slug_key UNIQUE (tenant_id, slug);
DROP INDEX booking.client_group_one_default_idx;
CREATE UNIQUE INDEX client_group_one_default_idx ON booking.client_group (tenant_id) WHERE is_default;
DROP INDEX booking.slot_override_all_date_idx;
CREATE UNIQUE INDEX slot_override_all_date_idx ON booking.slot_override (tenant_id, override_date) WHERE group_id IS NULL;
