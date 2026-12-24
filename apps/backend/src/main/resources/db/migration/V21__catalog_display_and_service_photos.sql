-- Services can be shown as an online-shop catalog: each group chooses List (as before) or Catalog, and each service
-- can have a small gallery of photos (public addresses in Supabase Storage, first one is the card's picture).

ALTER TABLE booking.client_group
    ADD COLUMN display_style varchar(16) NOT NULL DEFAULT 'LIST';

ALTER TABLE booking.service
    ADD COLUMN photo_urls varchar(500)[] NOT NULL DEFAULT '{}';
