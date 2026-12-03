-- The trip planner: a special kind of rental, just for buses, which always come with their
-- driver and conductor. Operators (rental owners) list buses and their crew; a traveller plans a
-- private trip day by day and asks buses for it; the operator answers with a price, and the
-- traveller confirms one.

-- Drivers and conductors, kept by their operator and assigned to buses.
CREATE TABLE trip_crew (
    id                  UUID          PRIMARY KEY,
    host_id             UUID          NOT NULL REFERENCES rental_hosts (id),
    role                VARCHAR(20)   NOT NULL,
    name                VARCHAR(80)   NOT NULL,
    photo_url           VARCHAR(500),
    years_experience    INT           NOT NULL,
    -- Drivers: years driving buses, licence class, accident-free years.
    bus_years           INT,
    licence_class       VARCHAR(20),
    accident_free_years INT,
    first_aid_trained   BOOLEAN       NOT NULL DEFAULT FALSE,
    languages           VARCHAR(100)  NOT NULL,
    regions             VARCHAR(300),
    about               VARCHAR(1000),
    version             BIGINT        NOT NULL,
    created_at          TIMESTAMPTZ   NOT NULL,
    updated_at          TIMESTAMPTZ   NOT NULL,
    CONSTRAINT chk_trip_crew_role CHECK (role IN ('DRIVER', 'CONDUCTOR')),
    CONSTRAINT chk_trip_crew_years CHECK (years_experience BETWEEN 0 AND 60)
);

CREATE INDEX ix_trip_crew_host ON trip_crew (host_id);

CREATE TABLE trip_buses (
    id                    UUID          PRIMARY KEY,
    host_id               UUID          NOT NULL REFERENCES rental_hosts (id),
    owner_id              UUID          NOT NULL,
    slug                  VARCHAR(120)  NOT NULL,
    name                  VARCHAR(100)  NOT NULL,
    make                  VARCHAR(40)   NOT NULL,
    model                 VARCHAR(60)   NOT NULL,
    year                  INT           NOT NULL,
    seats                 INT           NOT NULL,
    layout                VARCHAR(10)   NOT NULL,
    description           TEXT,
    insurance             VARCHAR(200),
    route_permit          VARCHAR(200),
    last_service_on       DATE,
    city                  VARCHAR(80)   NOT NULL,
    latitude              DOUBLE PRECISION NOT NULL,
    longitude             DOUBLE PRECISION NOT NULL,
    location              geography(Point, 4326) GENERATED ALWAYS AS
                              (ST_SetSRID(ST_MakePoint(longitude, latitude), 4326)::geography) STORED,
    per_km_rate           NUMERIC(10, 2) NOT NULL,
    min_km_per_day        INT           NOT NULL,
    crew_allowance        NUMERIC(10, 2) NOT NULL,
    overnight_note        VARCHAR(300),
    driver_id             UUID          NOT NULL REFERENCES trip_crew (id),
    conductor_id          UUID          NOT NULL REFERENCES trip_crew (id),
    status                VARCHAR(20)   NOT NULL,
    status_reason         VARCHAR(500),
    rating_count          INT           NOT NULL DEFAULT 0,
    rating_average        NUMERIC(3, 2),
    submitted_at          TIMESTAMPTZ,
    approved_at           TIMESTAMPTZ,
    version               BIGINT        NOT NULL,
    created_at            TIMESTAMPTZ   NOT NULL,
    updated_at            TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_trip_buses_slug UNIQUE (slug),
    CONSTRAINT chk_trip_buses_layout CHECK (layout IN ('2x1', '2x2', '2x3')),
    CONSTRAINT chk_trip_buses_seats CHECK (seats BETWEEN 10 AND 80),
    CONSTRAINT chk_trip_buses_status CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'SUSPENDED', 'PAUSED'))
);

CREATE INDEX ix_trip_buses_location ON trip_buses USING gist (location) WHERE status = 'APPROVED';
CREATE INDEX ix_trip_buses_host ON trip_buses (host_id);
CREATE INDEX ix_trip_buses_pending ON trip_buses (submitted_at) WHERE status = 'PENDING';

CREATE TABLE trip_bus_amenities (
    bus_id   UUID        NOT NULL REFERENCES trip_buses (id) ON DELETE CASCADE,
    amenity  VARCHAR(30) NOT NULL,
    PRIMARY KEY (bus_id, amenity)
);

CREATE TABLE trip_bus_photos (
    bus_id   UUID         NOT NULL REFERENCES trip_buses (id) ON DELETE CASCADE,
    position INT          NOT NULL,
    url      VARCHAR(500) NOT NULL,
    PRIMARY KEY (bus_id, position)
);

-- A traveller's trip: private, planned day by day.
CREATE TABLE trips (
    id              UUID          PRIMARY KEY,
    traveller_id    UUID          NOT NULL,
    traveller_name  VARCHAR(80)   NOT NULL,
    title           VARCHAR(100)  NOT NULL,
    purpose         VARCHAR(20)   NOT NULL,
    group_size      INT           NOT NULL,
    starts_on       DATE          NOT NULL,
    ends_on         DATE          NOT NULL,
    pickup_place    VARCHAR(200)  NOT NULL,
    pickup_latitude  DOUBLE PRECISION NOT NULL,
    pickup_longitude DOUBLE PRECISION NOT NULL,
    notes           VARCHAR(1000),
    distance_km     INT           NOT NULL,
    cancelled       BOOLEAN       NOT NULL DEFAULT FALSE,
    version         BIGINT        NOT NULL,
    created_at      TIMESTAMPTZ   NOT NULL,
    updated_at      TIMESTAMPTZ   NOT NULL,
    CONSTRAINT chk_trips_dates CHECK (starts_on <= ends_on),
    CONSTRAINT chk_trips_group CHECK (group_size BETWEEN 1 AND 80),
    CONSTRAINT chk_trips_purpose CHECK (purpose IN ('TOUR', 'PILGRIMAGE', 'SCHOOL', 'WEDDING', 'STAFF', 'OTHER'))
);

CREATE INDEX ix_trips_traveller ON trips (traveller_id, starts_on DESC);

-- The schedule: stops on each day, in order. Times are minutes after midnight, Sri Lanka time.
CREATE TABLE trip_stops (
    trip_id    UUID             NOT NULL REFERENCES trips (id) ON DELETE CASCADE,
    position   INT              NOT NULL,
    day        DATE             NOT NULL,
    minute     INT,
    place      VARCHAR(120)     NOT NULL,
    latitude   DOUBLE PRECISION,
    longitude  DOUBLE PRECISION,
    note       VARCHAR(300),
    overnight  BOOLEAN          NOT NULL DEFAULT FALSE,
    PRIMARY KEY (trip_id, position),
    CONSTRAINT chk_trip_stops_minute CHECK (minute IS NULL OR minute BETWEEN 0 AND 1439)
);

-- A traveller asks a bus for their trip; the operator quotes or declines; the traveller confirms.
CREATE TABLE trip_requests (
    id               UUID          PRIMARY KEY,
    trip_id          UUID          NOT NULL REFERENCES trips (id),
    bus_id           UUID          NOT NULL REFERENCES trip_buses (id),
    host_id          UUID          NOT NULL,
    owner_id         UUID          NOT NULL,
    traveller_id     UUID          NOT NULL,
    starts_on        DATE          NOT NULL,
    ends_on          DATE          NOT NULL,
    group_size       INT           NOT NULL,
    distance_km      INT           NOT NULL,
    message          VARCHAR(1000),
    phone            VARCHAR(30)   NOT NULL,
    status           VARCHAR(20)   NOT NULL,
    quote_amount     NUMERIC(12, 2),
    quote_note       VARCHAR(1000),
    owner_message    VARCHAR(500),
    quoted_at        TIMESTAMPTZ,
    confirmed_at     TIMESTAMPTZ,
    idempotency_key  VARCHAR(100)  NOT NULL,
    version          BIGINT        NOT NULL,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    CONSTRAINT uq_trip_requests_idempotency UNIQUE (traveller_id, idempotency_key),
    CONSTRAINT chk_trip_requests_status CHECK (status IN ('REQUESTED', 'QUOTED', 'CONFIRMED', 'DECLINED', 'WITHDRAWN', 'COMPLETED'))
);

CREATE INDEX ix_trip_requests_bus ON trip_requests (bus_id, starts_on) WHERE status = 'CONFIRMED';
CREATE INDEX ix_trip_requests_owner ON trip_requests (owner_id, starts_on DESC);
CREATE INDEX ix_trip_requests_trip ON trip_requests (trip_id);
-- One open request per trip and bus.
CREATE UNIQUE INDEX uq_trip_requests_open ON trip_requests (trip_id, bus_id) WHERE status IN ('REQUESTED', 'QUOTED', 'CONFIRMED');

-- One review per finished trip, of the bus and its crew.
CREATE TABLE trip_reviews (
    id           UUID          PRIMARY KEY,
    request_id   UUID          NOT NULL REFERENCES trip_requests (id),
    bus_id       UUID          NOT NULL REFERENCES trip_buses (id) ON DELETE CASCADE,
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
    CONSTRAINT uq_trip_reviews_request UNIQUE (request_id),
    CONSTRAINT chk_trip_reviews_rating CHECK (rating BETWEEN 1 AND 5)
);

CREATE INDEX ix_trip_reviews_bus ON trip_reviews (bus_id, created_at DESC) WHERE NOT hidden;

-- Reports cover bus reviews too: the subject says which table the review is in.
ALTER TABLE rental_review_reports DROP CONSTRAINT rental_review_reports_review_id_fkey;
ALTER TABLE rental_review_reports ADD COLUMN subject VARCHAR(10) NOT NULL DEFAULT 'VEHICLE';
ALTER TABLE rental_review_reports ADD CONSTRAINT chk_rental_review_reports_subject CHECK (subject IN ('VEHICLE', 'BUS'));
DROP INDEX ix_rental_review_reports_open;
CREATE INDEX ix_rental_review_reports_open ON rental_review_reports (subject, created_at) WHERE status = 'OPEN';
