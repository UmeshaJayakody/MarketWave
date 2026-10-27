-- search-service owns a read model of live ads (CQRS query side), a city gazetteer for
-- radius search, and saved searches. Nothing here is the source of truth for an ad:
-- listing-service is, and this database can be rebuilt by replaying its events.

-- Created by deploy/postgres/init for the service user; IF NOT EXISTS keeps this a no-op
-- there and sets them up in test databases (where the user is a superuser).
CREATE EXTENSION IF NOT EXISTS postgis;
CREATE EXTENSION IF NOT EXISTS pg_trgm;
CREATE EXTENSION IF NOT EXISTS unaccent;

-- One row per ad that has ever been live. Unpublished or removed ads stay as tombstones
-- (live = false) so an older event replayed later cannot bring them back: every write is
-- conditional on source_event_at (last writer wins by event time, not arrival order).
CREATE TABLE ad_documents (
    ad_id             UUID PRIMARY KEY,
    live              BOOLEAN      NOT NULL,
    source_event_at   TIMESTAMPTZ  NOT NULL,
    indexed_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),

    slug              VARCHAR(160),
    owner_id          UUID,
    store_id          UUID,
    title             VARCHAR(160),
    category_id       INT,
    category_slug     VARCHAR(60),
    category_name     VARCHAR(80),
    brand_id          INT,
    brand_slug        VARCHAR(60),
    brand_name        VARCHAR(80),
    model_id          INT,
    model_slug        VARCHAR(80),
    model_name        VARCHAR(80),
    body_type_id      INT,
    body_type_slug    VARCHAR(60),
    body_type_name    VARCHAR(80),
    manufacture_year  INT,
    registration_year INT,
    mileage_km        INT,
    fuel_type         VARCHAR(20),
    transmission      VARCHAR(20),
    condition         VARCHAR(20),
    engine_cc         INT,
    color             VARCHAR(40),
    features          TEXT[]       NOT NULL DEFAULT '{}',
    price             NUMERIC(15, 2),
    currency          VARCHAR(3),
    negotiable        BOOLEAN,
    country           VARCHAR(2),
    city              VARCHAR(100),
    -- From the ad's own coordinates when it has them, else the centre of its city.
    location          GEOGRAPHY(Point, 4326),
    location_source   VARCHAR(10),
    cover_image_url   TEXT,
    photo_count       INT          NOT NULL DEFAULT 0,
    published_at      TIMESTAMPTZ,
    expires_at        TIMESTAMPTZ,
    -- Weighted full-text vector: title, make and model (A), city and category (B), description (C).
    search_vector     TSVECTOR,

    CONSTRAINT chk_ad_documents_location_source CHECK (location_source IN ('AD', 'CITY'))
);

-- Partial indexes: queries only ever read live rows.
CREATE INDEX ix_ad_documents_text ON ad_documents USING GIN (search_vector) WHERE live;
CREATE INDEX ix_ad_documents_location ON ad_documents USING GIST (location) WHERE live;
CREATE INDEX ix_ad_documents_newest ON ad_documents (published_at DESC, ad_id DESC) WHERE live;
CREATE INDEX ix_ad_documents_price ON ad_documents (price, ad_id) WHERE live;
CREATE INDEX ix_ad_documents_brand_model ON ad_documents (brand_slug, model_slug) WHERE live;
CREATE INDEX ix_ad_documents_category ON ad_documents (category_slug) WHERE live;
-- Suggestions ("toy" -> Toyota Aqua, Toyota Prius) and typo-tolerant fallback search.
CREATE INDEX ix_ad_documents_make_model_trgm ON ad_documents
    USING GIN ((brand_name || ' ' || model_name) gin_trgm_ops) WHERE live;
CREATE INDEX ix_ad_documents_title_trgm ON ad_documents USING GIN (title gin_trgm_ops) WHERE live;
-- For purging old tombstones.
CREATE INDEX ix_ad_documents_tombstones ON ad_documents (source_event_at) WHERE NOT live;

-- Gazetteer: where a city is, for "within 25 km of Kandy" and for ads without coordinates.
CREATE TABLE cities (
    id        SERIAL PRIMARY KEY,
    country   VARCHAR(2)   NOT NULL,
    slug      VARCHAR(100) NOT NULL,
    name      VARCHAR(100) NOT NULL,
    district  VARCHAR(100),
    location  GEOGRAPHY(Point, 4326) NOT NULL,
    CONSTRAINT uq_cities_country_slug UNIQUE (country, slug)
);

CREATE INDEX ix_cities_name_trgm ON cities USING GIN (lower(name) gin_trgm_ops);
CREATE INDEX ix_cities_location ON cities USING GIST (location);

-- A search a user saved, with its criteria in columns so that a new ad can be matched
-- against every saved search in one indexed query (a reverse search, or "percolator").
CREATE TABLE saved_searches (
    id               UUID PRIMARY KEY,
    user_id          UUID          NOT NULL,
    name             VARCHAR(100)  NOT NULL,
    -- The /vehicles query string as saved, to run it again exactly.
    query_string     VARCHAR(1000) NOT NULL,
    q                VARCHAR(200),
    category_slug    VARCHAR(60),
    brand_slug       VARCHAR(60),
    model_slug       VARCHAR(80),
    body_type_slug   VARCHAR(60),
    fuel_type        VARCHAR(20),
    transmission     VARCHAR(20),
    condition        VARCHAR(20),
    year_min         INT,
    year_max         INT,
    price_min        NUMERIC(15, 2),
    price_max        NUMERIC(15, 2),
    mileage_max      INT,
    country          VARCHAR(2),
    city             VARCHAR(100),
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    radius_km        INT,
    alerts_enabled   BOOLEAN       NOT NULL DEFAULT TRUE,
    match_count      INT           NOT NULL DEFAULT 0,
    last_matched_at  TIMESTAMPTZ,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,

    CONSTRAINT chk_saved_searches_radius CHECK ((latitude IS NULL) = (radius_km IS NULL))
);

CREATE INDEX ix_saved_searches_user ON saved_searches (user_id, created_at DESC);
CREATE INDEX ix_saved_searches_alerting ON saved_searches (brand_slug, category_slug) WHERE alerts_enabled;

-- Which ads each saved search has already alerted about, so a re-published ad
-- (paused and reactivated, say) does not alert twice.
CREATE TABLE saved_search_matches (
    saved_search_id  UUID        NOT NULL REFERENCES saved_searches (id) ON DELETE CASCADE,
    ad_id            UUID        NOT NULL,
    matched_at       TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (saved_search_id, ad_id)
);
