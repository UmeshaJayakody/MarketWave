-- Wanted requests: buyers say what they are looking for. Every newly published ad is matched
-- against the open ones (a reverse search, like saved searches: criteria in columns), and
-- sellers can offer one of their live ads to a request.
CREATE TABLE wanted_requests (
    id               UUID PRIMARY KEY,
    user_id          UUID           NOT NULL,
    -- Shown on the public board instead of the buyer's full name: "Nimal P."
    buyer_name       VARCHAR(60)    NOT NULL,
    title            VARCHAR(120)   NOT NULL,
    description      VARCHAR(1000),
    -- The /vehicles query string for the criteria, to browse what already matches.
    query_string     VARCHAR(1000)  NOT NULL,
    country          VARCHAR(2)     NOT NULL,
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
    place_name       VARCHAR(100),
    latitude         DOUBLE PRECISION,
    longitude        DOUBLE PRECISION,
    radius_km        INT,
    status           VARCHAR(10)    NOT NULL,
    match_count      INT            NOT NULL DEFAULT 0,
    last_matched_at  TIMESTAMPTZ,
    expires_at       TIMESTAMPTZ    NOT NULL,
    closed_at        TIMESTAMPTZ,
    created_at       TIMESTAMPTZ    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL,
    version          BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT chk_wanted_requests_status CHECK (status IN ('OPEN', 'CLOSED')),
    CONSTRAINT chk_wanted_requests_radius CHECK ((latitude IS NULL) = (radius_km IS NULL))
);

-- The public board: open requests per country, newest first.
CREATE INDEX ix_wanted_requests_board ON wanted_requests (country, created_at DESC, id DESC) WHERE status = 'OPEN';
CREATE INDEX ix_wanted_requests_user ON wanted_requests (user_id, created_at DESC);
-- Matching a new ad looks at open requests only.
CREATE INDEX ix_wanted_requests_matching ON wanted_requests (brand_slug, category_slug) WHERE status = 'OPEN';

-- Ads matched to a request: found automatically when published (AUTO) or offered by their
-- seller (OFFERED). One row per request and ad, so nobody hears about the same ad twice.
CREATE TABLE wanted_matches (
    request_id  UUID          NOT NULL REFERENCES wanted_requests (id) ON DELETE CASCADE,
    ad_id       UUID          NOT NULL,
    source      VARCHAR(10)   NOT NULL,
    offered_by  UUID,
    message     VARCHAR(500),
    matched_at  TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (request_id, ad_id),
    CONSTRAINT chk_wanted_matches_source CHECK (source IN ('AUTO', 'OFFERED'))
);

CREATE INDEX ix_wanted_matches_offers ON wanted_matches (request_id, offered_by) WHERE offered_by IS NOT NULL;
