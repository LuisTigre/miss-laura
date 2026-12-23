-- The language each client last booked in, the language stored with each queued message, and the language the owner
-- uses in her panel. Messages are written in these; null means not known yet (English for the owner).
alter table client add column language varchar(2);
alter table notification add column language varchar(2);
alter table notification_settings add column owner_language varchar(2);
