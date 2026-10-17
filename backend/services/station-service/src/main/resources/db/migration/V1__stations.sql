-- station-service: service, wash and EV charging stations, their bookings, offers and reviews.
-- IDs are UUIDv7 from the application. The database init script creates PostGIS as superuser;
-- this line is for test databases, where the migration runs as one.
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE stations (
    id               UUID         PRIMARY KEY,
    owner_id         UUID         NOT NULL,
    slug             VARCHAR(90)  NOT NULL,
    name             VARCHAR(80)  NOT NULL,
    description      TEXT,
    phone            VARCHAR(30)  NOT NULL,
    whatsapp         VARCHAR(30),
    address          VARCHAR(200) NOT NULL,
    city             VARCHAR(80)  NOT NULL,
    country          VARCHAR(2)   NOT NULL,
    latitude         DOUBLE PRECISION NOT NULL,
    longitude        DOUBLE PRECISION NOT NULL,
    -- Kept in step by Postgres: radius search uses its GiST index.
    location         geography(Point, 4326) GENERATED ALWAYS AS
                         (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography) STORED,
    logo_url         VARCHAR(500),
    cover_url        VARCHAR(500),
    status           VARCHAR(20)  NOT NULL,
    status_reason    VARCHAR(500),
    bays             INT          NOT NULL,
    bookings_open    BOOLEAN      NOT NULL,
    slot_minutes     INT          NOT NULL,
    rating_count     INT          NOT NULL DEFAULT 0,
    rating_average   NUMERIC(3, 2),
    submitted_at     TIMESTAMPTZ,
    approved_at      TIMESTAMPTZ,
    version          BIGINT       NOT NULL,
    created_at       TIMESTAMPTZ  NOT NULL,
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_stations_slug UNIQUE (slug),
    CONSTRAINT chk_stations_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED')),
    CONSTRAINT chk_stations_bays CHECK (bays BETWEEN 1 AND 20),
    CONSTRAINT chk_stations_slot CHECK (slot_minutes IN (30, 60))
);

CREATE INDEX ix_stations_location ON stations USING gist (location) WHERE status = 'APPROVED';
CREATE INDEX ix_stations_owner ON stations (owner_id);
CREATE INDEX ix_stations_pending ON stations (submitted_at) WHERE status = 'PENDING';

CREATE TABLE station_types (
    station_id UUID        NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    type       VARCHAR(20) NOT NULL,
    PRIMARY KEY (station_id, type),
    CONSTRAINT chk_station_types CHECK (type IN ('SERVICE', 'WASH', 'CHARGING'))
);

-- What the station offers, with prices. A booking keeps the key and the name at the time.
CREATE TABLE station_services (
    station_id  UUID          NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    position    INT           NOT NULL,
    item_key    VARCHAR(40)   NOT NULL,
    name        VARCHAR(80)   NOT NULL,
    description VARCHAR(300),
    price       NUMERIC(12, 2),
    minutes     INT,
    PRIMARY KEY (station_id, position)
);

CREATE TABLE station_chargers (
    station_id UUID         NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    position   INT          NOT NULL,
    connector  VARCHAR(20)  NOT NULL,
    power_kw   NUMERIC(6, 1) NOT NULL,
    how_many   INT          NOT NULL,
    PRIMARY KEY (station_id, position),
    CONSTRAINT chk_station_chargers CHECK (connector IN ('CCS2', 'TYPE2', 'CHADEMO', 'GBT', 'TYPE1'))
);

-- Opening hours in Sri Lanka time; a day with no row is closed.
CREATE TABLE station_hours (
    station_id UUID       NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    day        VARCHAR(3) NOT NULL,
    opens      TIME       NOT NULL,
    closes     TIME       NOT NULL,
    PRIMARY KEY (station_id, day),
    CONSTRAINT chk_station_hours CHECK (opens < closes)
);

CREATE TABLE station_photos (
    station_id UUID         NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    position   INT          NOT NULL,
    url        VARCHAR(500) NOT NULL,
    PRIMARY KEY (station_id, position)
);

CREATE TABLE offers (
    id          UUID         PRIMARY KEY,
    station_id  UUID         NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    title       VARCHAR(80)  NOT NULL,
    description VARCHAR(500),
    price_label VARCHAR(40),
    image_url   VARCHAR(500),
    starts_on   DATE         NOT NULL,
    ends_on     DATE         NOT NULL,
    version     BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_offers_dates CHECK (starts_on <= ends_on)
);

CREATE INDEX ix_offers_station ON offers (station_id, ends_on);

CREATE TABLE reviews (
    id           UUID          PRIMARY KEY,
    station_id   UUID          NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    author_id    UUID          NOT NULL,
    author_name  VARCHAR(80)   NOT NULL,
    rating       INT           NOT NULL,
    comment      VARCHAR(1000),
    reply        VARCHAR(1000),
    replied_at   TIMESTAMPTZ,
    hidden       BOOLEAN       NOT NULL DEFAULT FALSE,
    version      BIGINT        NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    updated_at   TIMESTAMPTZ   NOT NULL,
    -- One review per person per station: writing again edits it.
    CONSTRAINT uq_reviews_author UNIQUE (station_id, author_id),
    CONSTRAINT chk_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX ix_reviews_station ON reviews (station_id, created_at DESC) WHERE NOT hidden;

CREATE TABLE review_reports (
    id          UUID         PRIMARY KEY,
    review_id   UUID         NOT NULL REFERENCES reviews (id) ON DELETE CASCADE,
    reporter_id UUID         NOT NULL,
    reason      VARCHAR(20)  NOT NULL,
    note        VARCHAR(500),
    status      VARCHAR(20)  NOT NULL,
    version     BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_review_reports UNIQUE (review_id, reporter_id),
    CONSTRAINT chk_review_reports_reason CHECK (reason IN ('SPAM', 'OFFENSIVE', 'FALSE', 'OTHER')),
    CONSTRAINT chk_review_reports_status CHECK (status IN ('OPEN', 'HIDDEN', 'DISMISSED'))
);

CREATE INDEX ix_review_reports_open ON review_reports (created_at) WHERE status = 'OPEN';

CREATE TABLE bookings (
    id              UUID          PRIMARY KEY,
    station_id      UUID          NOT NULL REFERENCES stations (id) ON DELETE CASCADE,
    customer_id     UUID          NOT NULL,
    customer_name   VARCHAR(80)   NOT NULL,
    customer_email  VARCHAR(254),
    customer_phone  VARCHAR(30)   NOT NULL,
    service_key     VARCHAR(40),
    service_name    VARCHAR(80),
    starts_at       TIMESTAMPTZ   NOT NULL,
    note            VARCHAR(500),
    status          VARCHAR(20)   NOT NULL,
    owner_message   VARCHAR(500),
    idempotency_key VARCHAR(100)  NOT NULL,
    version         BIGINT        NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL,
    updated_at      TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_bookings_idempotency UNIQUE (customer_id, idempotency_key),
    CONSTRAINT chk_bookings_status CHECK (status IN ('REQUESTED', 'ACCEPTED', 'DECLINED', 'CANCELLED'))
);

CREATE INDEX ix_bookings_station_time ON bookings (station_id, starts_at) WHERE status IN ('REQUESTED', 'ACCEPTED');
CREATE INDEX ix_bookings_customer ON bookings (customer_id, starts_at DESC);
-- A person holds one open request or booking per station and time.
CREATE UNIQUE INDEX uq_bookings_customer_slot ON bookings (station_id, customer_id, starts_at)
    WHERE status IN ('REQUESTED', 'ACCEPTED');
