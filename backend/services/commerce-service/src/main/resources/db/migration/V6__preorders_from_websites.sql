-- Registrations made on a dealer's own website, by that site's customer: the dealer's store.
-- Null for registrations made on MarketWave.
ALTER TABLE preorders ADD COLUMN site_id UUID;
