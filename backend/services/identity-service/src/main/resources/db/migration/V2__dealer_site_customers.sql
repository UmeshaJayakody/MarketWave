-- Customers of dealer websites. Each dealer's site has its own accounts, kept apart from
-- MarketWave's: a null site_id is a MarketWave account. The same email can have an account on
-- MarketWave and on several dealer sites, so an email is unique per site, not overall.
ALTER TABLE users
    ADD COLUMN site_id     UUID,         -- the dealer's store
    ADD COLUMN site_handle VARCHAR(40);  -- its web address ({handle}.<root domain>); handles never change

ALTER TABLE users DROP CONSTRAINT uq_users_email;
CREATE UNIQUE INDEX uq_users_marketwave_email ON users (email) WHERE site_id IS NULL;
CREATE UNIQUE INDEX uq_users_site_email ON users (site_id, email) WHERE site_id IS NOT NULL;

ALTER TABLE users
    ADD CONSTRAINT chk_users_site CHECK ((site_id IS NULL) = (site_handle IS NULL));

ALTER TABLE user_roles DROP CONSTRAINT chk_user_roles_role;
ALTER TABLE user_roles
    ADD CONSTRAINT chk_user_roles_role CHECK (role IN ('BUYER', 'SELLER', 'MODERATOR', 'ADMIN', 'CUSTOMER'));
