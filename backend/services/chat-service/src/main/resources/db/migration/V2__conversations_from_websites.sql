-- Conversations a dealer website's customer started there: the dealer's store. Null when the
-- buyer wrote on MarketWave.
ALTER TABLE conversations ADD COLUMN buyer_site_id UUID;
