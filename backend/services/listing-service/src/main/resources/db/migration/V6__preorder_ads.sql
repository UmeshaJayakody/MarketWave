-- Pre-order ads: a dealer's vehicle that is on its way. Buyers register for it in
-- commerce-service; here the ad says when it should arrive and where it comes from.
ALTER TABLE vehicle_ads
    ADD COLUMN availability     VARCHAR(10) NOT NULL DEFAULT 'IN_STOCK',
    -- The first day of the month it should arrive.
    ADD COLUMN expected_arrival DATE,
    -- ISO 3166 country code, e.g. JP.
    ADD COLUMN origin_country   VARCHAR(2),
    ADD CONSTRAINT chk_vehicle_ads_availability CHECK (availability IN ('IN_STOCK', 'PRE_ORDER')),
    -- Only a store's ad can be a pre-order, and a pre-order always says when and where from.
    ADD CONSTRAINT chk_vehicle_ads_preorder CHECK (
        (availability = 'IN_STOCK' AND expected_arrival IS NULL AND origin_country IS NULL)
        OR (availability = 'PRE_ORDER' AND store_id IS NOT NULL AND expected_arrival IS NOT NULL AND origin_country IS NOT NULL));
