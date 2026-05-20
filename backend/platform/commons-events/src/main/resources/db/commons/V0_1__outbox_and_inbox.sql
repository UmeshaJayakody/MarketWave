-- Shared by every service that publishes or consumes events (Flyway location classpath:db/commons).

-- Transactional outbox: events are written in the same DB transaction as the state change,
-- then relayed to Kafka. This avoids the dual-write problem (DB commit succeeds but the
-- Kafka send fails, or the reverse).
CREATE TABLE outbox_events (
    id             BIGSERIAL    PRIMARY KEY,          -- relay order
    event_id       UUID         NOT NULL UNIQUE,      -- consumers dedupe on this
    topic          VARCHAR(200) NOT NULL,
    aggregate_type VARCHAR(100) NOT NULL,
    aggregate_id   VARCHAR(100) NOT NULL,             -- Kafka key: per-aggregate ordering
    event_type     VARCHAR(150) NOT NULL,
    payload        JSONB        NOT NULL,
    trace_id       VARCHAR(64),
    span_id        VARCHAR(32),
    occurred_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    published_at   TIMESTAMPTZ,
    attempts       INT          NOT NULL DEFAULT 0,
    last_error     TEXT
);

CREATE INDEX idx_outbox_events_unpublished ON outbox_events (id) WHERE published_at IS NULL;
CREATE INDEX idx_outbox_events_published_at ON outbox_events (published_at) WHERE published_at IS NOT NULL;

-- Inbox / idempotent consumer: one row per (event, consumer) already handled.
CREATE TABLE processed_events (
    event_id     UUID         NOT NULL,
    consumer     VARCHAR(150) NOT NULL,
    processed_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    PRIMARY KEY (event_id, consumer)
);

-- ShedLock: leader election for scheduled jobs across service replicas.
CREATE TABLE shedlock (
    name       VARCHAR(64)  PRIMARY KEY,
    lock_until TIMESTAMPTZ  NOT NULL,
    locked_at  TIMESTAMPTZ  NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);
