-- Customers of dealer websites: which site (the dealer's store and its handle) the account
-- belongs to, so their links and emails lead back to that site. Null for MarketWave accounts.
ALTER TABLE recipients
    ADD COLUMN site_id     UUID,
    ADD COLUMN site_handle VARCHAR(40);
