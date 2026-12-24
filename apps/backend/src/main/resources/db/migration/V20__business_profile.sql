-- Business profile: each business gets its own brand (logo, cover, colour), contact (WhatsApp, address) and default
-- currency. Images live in Supabase Storage; only their public addresses are kept here. Empty means today's look.

ALTER TABLE booking.business_settings
    ADD COLUMN logo_url varchar(500),
    ADD COLUMN cover_url varchar(500),
    ADD COLUMN brand_color varchar(7),
    ADD COLUMN whatsapp varchar(40),
    ADD COLUMN address varchar(300),
    ADD COLUMN default_currency varchar(3) NOT NULL DEFAULT 'PLN';

-- A copy of the logo on the business itself, for the owner's header and the platform admin's list.
ALTER TABLE booking.tenant
    ADD COLUMN logo_url varchar(500);
