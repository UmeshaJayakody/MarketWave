-- What ads have asked, and when: the source of each model's price history. One row per
-- price an ad was live at. A price change closes the open row and opens another; pausing,
-- selling or removing the ad closes it. Rows outlive the ad (they are market history, not
-- an index), so a spec's history reaches back to the first ad of it on MarketWave.
CREATE TABLE price_observations (
    id               BIGSERIAL      PRIMARY KEY,
    ad_id            UUID           NOT NULL,
    country          VARCHAR(2)     NOT NULL,
    brand_slug       VARCHAR(60)    NOT NULL,
    model_slug       VARCHAR(80)    NOT NULL,
    manufacture_year INT            NOT NULL,
    fuel_type        VARCHAR(20),
    transmission     VARCHAR(20),
    price            NUMERIC(15, 2) NOT NULL,
    currency         VARCHAR(3)     NOT NULL,
    live_from        TIMESTAMPTZ    NOT NULL,
    -- Null while the ad is still live at this price.
    live_to          TIMESTAMPTZ,

    CONSTRAINT chk_price_observations_positive CHECK (price > 0),
    CONSTRAINT chk_price_observations_period CHECK (live_to IS NULL OR live_to >= live_from)
);

-- At most one open price per ad.
CREATE UNIQUE INDEX ux_price_observations_open ON price_observations (ad_id) WHERE live_to IS NULL;
-- "Same spec": the history query filters on all of these, then reads periods by time.
CREATE INDEX ix_price_observations_spec
    ON price_observations (country, brand_slug, model_slug, manufacture_year, currency, live_from);

-- Ads live before this table existed start their history at their publish time.
INSERT INTO price_observations (ad_id, country, brand_slug, model_slug, manufacture_year, fuel_type, transmission,
                                price, currency, live_from)
SELECT ad_id, country, brand_slug, model_slug, manufacture_year, fuel_type, transmission, price, currency,
       coalesce(published_at, source_event_at)
FROM ad_documents
WHERE live AND price > 0 AND country IS NOT NULL AND brand_slug IS NOT NULL AND model_slug IS NOT NULL
  AND manufacture_year IS NOT NULL AND currency IS NOT NULL;
