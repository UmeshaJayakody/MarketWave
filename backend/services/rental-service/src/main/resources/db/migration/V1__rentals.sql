-- rental-service: people and businesses who rent out vehicles, their vehicles, the days they
-- are booked or blocked, the bookings themselves, and reviews.
-- IDs are UUIDv7 from the application. The database init script creates PostGIS as superuser;
-- this line is for test databases, where the migration runs as one.
CREATE EXTENSION IF NOT EXISTS postgis;

-- One per account: the owner's public page.
CREATE TABLE rental_hosts (
    id              UUID         PRIMARY KEY,
    user_id         UUID         NOT NULL,
    slug            VARCHAR(90)  NOT NULL,
    name            VARCHAR(80)  NOT NULL,
    kind            VARCHAR(20)  NOT NULL,
    about           TEXT,
    logo_url        VARCHAR(500),
    cover_url       VARCHAR(500),
    phone           VARCHAR(30)  NOT NULL,
    whatsapp        VARCHAR(30),
    email           VARCHAR(254),
    address         VARCHAR(200),
    city            VARCHAR(80)  NOT NULL,
    latitude        DOUBLE PRECISION NOT NULL,
    longitude       DOUBLE PRECISION NOT NULL,
    rating_count    INT          NOT NULL DEFAULT 0,
    rating_average  NUMERIC(3, 2),
    version         BIGINT       NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_rental_hosts_user UNIQUE (user_id),
    CONSTRAINT uq_rental_hosts_slug UNIQUE (slug),
    CONSTRAINT chk_rental_hosts_kind CHECK (kind IN ('BUSINESS', 'INDIVIDUAL'))
);

CREATE TABLE rental_vehicles (
    id              UUID          PRIMARY KEY,
    host_id         UUID          NOT NULL REFERENCES rental_hosts (id),
    owner_id        UUID          NOT NULL,
    slug            VARCHAR(120)  NOT NULL,
    title           VARCHAR(100)  NOT NULL,
    category        VARCHAR(20)   NOT NULL,
    make            VARCHAR(40)   NOT NULL,
    model           VARCHAR(60)   NOT NULL,
    year            INT           NOT NULL,
    transmission    VARCHAR(20)   NOT NULL,
    fuel            VARCHAR(20)   NOT NULL,
    seats           INT           NOT NULL,
    luggage         INT,
    air_conditioned BOOLEAN       NOT NULL,
    description     TEXT,
    city            VARCHAR(80)   NOT NULL,
    latitude        DOUBLE PRECISION NOT NULL,
    longitude       DOUBLE PRECISION NOT NULL,
    -- Kept in step by Postgres: radius search uses its GiST index.
    location        geography(Point, 4326) GENERATED ALWAYS AS
                        (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography) STORED,
    daily_rate      NUMERIC(12, 2) NOT NULL,
    -- For a whole week; days beyond full weeks are charged per day, never more than a week.
    weekly_rate     NUMERIC(12, 2),
    -- Null: no limit.
    km_per_day      INT,
    extra_km_rate   NUMERIC(10, 2),
    deposit         NUMERIC(12, 2),
    driver_option   VARCHAR(20)   NOT NULL,
    driver_daily_rate NUMERIC(12, 2),
    min_age         INT,
    licence_years   INT,
    rules           VARCHAR(1000),
    min_days        INT           NOT NULL,
    max_days        INT           NOT NULL,
    status          VARCHAR(20)   NOT NULL,
    status_reason   VARCHAR(500),
    rating_count    INT           NOT NULL DEFAULT 0,
    rating_average  NUMERIC(3, 2),
    submitted_at    TIMESTAMPTZ,
    approved_at     TIMESTAMPTZ,
    version         BIGINT        NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL,
    updated_at      TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_rental_vehicles_slug UNIQUE (slug),
    CONSTRAINT chk_rental_vehicles_category CHECK (category IN
        ('CAR', 'SUV', 'VAN', 'PICKUP', 'MOTORCYCLE', 'THREE_WHEELER', 'BUS', 'LORRY')),
    CONSTRAINT chk_rental_vehicles_driver CHECK (driver_option IN ('SELF_DRIVE', 'WITH_DRIVER', 'EITHER')),
    CONSTRAINT chk_rental_vehicles_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'PAUSED')),
    CONSTRAINT chk_rental_vehicles_days CHECK (min_days >= 1 AND max_days >= min_days)
);

CREATE INDEX ix_rental_vehicles_location ON rental_vehicles USING gist (location) WHERE status = 'APPROVED';
CREATE INDEX ix_rental_vehicles_host ON rental_vehicles (host_id);
CREATE INDEX ix_rental_vehicles_pending ON rental_vehicles (submitted_at) WHERE status = 'PENDING';

CREATE TABLE rental_vehicle_features (
    vehicle_id UUID        NOT NULL REFERENCES rental_vehicles (id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    feature    VARCHAR(60) NOT NULL,
    PRIMARY KEY (vehicle_id, position)
);

CREATE TABLE rental_vehicle_photos (
    vehicle_id UUID         NOT NULL REFERENCES rental_vehicles (id) ON DELETE CASCADE,
    position   INT          NOT NULL,
    url        VARCHAR(500) NOT NULL,
    PRIMARY KEY (vehicle_id, position)
);

-- Days the owner keeps the vehicle back (servicing, their own use). Both days included.
CREATE TABLE rental_blocks (
    id          UUID         PRIMARY KEY,
    vehicle_id  UUID         NOT NULL REFERENCES rental_vehicles (id) ON DELETE CASCADE,
    starts_on   DATE         NOT NULL,
    ends_on     DATE         NOT NULL,
    note        VARCHAR(200),
    version     BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_rental_blocks_dates CHECK (starts_on <= ends_on)
);

CREATE INDEX ix_rental_blocks_vehicle ON rental_blocks (vehicle_id, ends_on);

-- A renter asks for days; the owner accepts or declines. The price is worked out when asked
-- and kept, so later rate changes don't touch it. Pickup and return times are minutes after
-- midnight in Sri Lanka time; the pickup day and the return day are both taken.
CREATE TABLE rental_bookings (
    id                 UUID          PRIMARY KEY,
    vehicle_id         UUID          NOT NULL REFERENCES rental_vehicles (id),
    host_id            UUID          NOT NULL,
    owner_id           UUID          NOT NULL,
    renter_id          UUID          NOT NULL,
    renter_name        VARCHAR(80)   NOT NULL,
    renter_email       VARCHAR(254),
    renter_phone       VARCHAR(30)   NOT NULL,
    starts_on          DATE          NOT NULL,
    ends_on            DATE          NOT NULL,
    pickup_minute      INT           NOT NULL,
    return_minute      INT           NOT NULL,
    with_driver        BOOLEAN       NOT NULL,
    pickup_place       VARCHAR(200),
    message            VARCHAR(1000),
    days               INT           NOT NULL,
    vehicle_amount     NUMERIC(12, 2) NOT NULL,
    driver_amount      NUMERIC(12, 2) NOT NULL,
    total              NUMERIC(12, 2) NOT NULL,
    deposit            NUMERIC(12, 2),
    status             VARCHAR(20)   NOT NULL,
    owner_message      VARCHAR(500),
    deposit_paid       NUMERIC(12, 2),
    deposit_reference  VARCHAR(60),
    deposit_paid_on    DATE,
    completed_at       TIMESTAMPTZ,
    idempotency_key    VARCHAR(100)  NOT NULL,
    version            BIGINT        NOT NULL,
    created_at         TIMESTAMPTZ   NOT NULL,
    updated_at         TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_rental_bookings_idempotency UNIQUE (renter_id, idempotency_key),
    CONSTRAINT chk_rental_bookings_dates CHECK (starts_on <= ends_on),
    CONSTRAINT chk_rental_bookings_minutes CHECK (pickup_minute BETWEEN 0 AND 1439 AND return_minute BETWEEN 0 AND 1439),
    CONSTRAINT chk_rental_bookings_status CHECK (status IN ('REQUESTED', 'ACCEPTED', 'DECLINED', 'CANCELLED', 'COMPLETED'))
);

CREATE INDEX ix_rental_bookings_vehicle ON rental_bookings (vehicle_id, starts_on) WHERE status IN ('REQUESTED', 'ACCEPTED');
CREATE INDEX ix_rental_bookings_owner ON rental_bookings (owner_id, starts_on DESC);
CREATE INDEX ix_rental_bookings_renter ON rental_bookings (renter_id, starts_on DESC);

-- One review per booking, by its renter, once the rental has ended.
CREATE TABLE rental_reviews (
    id           UUID          PRIMARY KEY,
    booking_id   UUID          NOT NULL REFERENCES rental_bookings (id),
    vehicle_id   UUID          NOT NULL REFERENCES rental_vehicles (id) ON DELETE CASCADE,
    host_id      UUID          NOT NULL,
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
    CONSTRAINT uq_rental_reviews_booking UNIQUE (booking_id),
    CONSTRAINT chk_rental_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX ix_rental_reviews_vehicle ON rental_reviews (vehicle_id, created_at DESC) WHERE NOT hidden;
CREATE INDEX ix_rental_reviews_host ON rental_reviews (host_id, created_at DESC) WHERE NOT hidden;

CREATE TABLE rental_review_reports (
    id          UUID         PRIMARY KEY,
    review_id   UUID         NOT NULL REFERENCES rental_reviews (id) ON DELETE CASCADE,
    reporter_id UUID         NOT NULL,
    reason      VARCHAR(20)  NOT NULL,
    note        VARCHAR(500),
    status      VARCHAR(20)  NOT NULL,
    version     BIGINT       NOT NULL,
    created_at  TIMESTAMPTZ  NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_rental_review_reports UNIQUE (review_id, reporter_id),
    CONSTRAINT chk_rental_review_reports_reason CHECK (reason IN ('SPAM', 'OFFENSIVE', 'FALSE', 'OTHER')),
    CONSTRAINT chk_rental_review_reports_status CHECK (status IN ('OPEN', 'HIDDEN', 'DISMISSED'))
);

CREATE INDEX ix_rental_review_reports_open ON rental_review_reports (created_at) WHERE status = 'OPEN';
