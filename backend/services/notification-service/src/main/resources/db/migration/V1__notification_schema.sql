-- notification-service: the in-app feed, what each person wants to hear about, and outgoing email.

-- What is needed to email someone, kept current from identity events (no call to identity-service).
CREATE TABLE recipients (
    user_id         UUID PRIMARY KEY,
    email           VARCHAR(254),
    display_name    VARCHAR(80),
    email_verified  BOOLEAN      NOT NULL DEFAULT FALSE,
    suspended       BOOLEAN      NOT NULL DEFAULT FALSE,
    updated_at      TIMESTAMPTZ  NOT NULL
);

CREATE TABLE notifications (
    id               UUID PRIMARY KEY,
    user_id          UUID          NOT NULL,
    category         VARCHAR(30)   NOT NULL,
    type             VARCHAR(40)   NOT NULL,
    title            VARCHAR(200)  NOT NULL,
    body             VARCHAR(500),
    -- A path in the web app ("/ads/toyota-aqua-..."), so the same link works on every domain.
    link             VARCHAR(300),
    image_url        VARCHAR(500),
    -- The event that caused it: one notification per (event, person), even if the event is redelivered.
    source_event_id  UUID          NOT NULL,
    read_at          TIMESTAMPTZ,
    created_at       TIMESTAMPTZ   NOT NULL,
    updated_at       TIMESTAMPTZ   NOT NULL,
    version          BIGINT        NOT NULL DEFAULT 0,

    CONSTRAINT uq_notifications_source UNIQUE (source_event_id, user_id),
    CONSTRAINT chk_notifications_category CHECK (category IN ('ACCOUNT', 'LISTINGS', 'SAVED_SEARCHES', 'MESSAGES'))
);

-- The feed, newest first (keyset paging), and the unread badge.
CREATE INDEX ix_notifications_feed ON notifications (user_id, created_at DESC, id DESC);
CREATE INDEX ix_notifications_unread ON notifications (user_id) WHERE read_at IS NULL;

-- Only choices people actually changed are stored; everything else uses the category's default.
CREATE TABLE notification_preferences (
    user_id     UUID         NOT NULL,
    category    VARCHAR(30)  NOT NULL,
    in_app      BOOLEAN      NOT NULL,
    email       BOOLEAN      NOT NULL,
    updated_at  TIMESTAMPTZ  NOT NULL,
    PRIMARY KEY (user_id, category)
);

-- Outgoing email, written in the same transaction as the notification (an outbox for email):
-- nothing is sent for a change that rolled back, and nothing is lost if SMTP is down.
-- IMMEDIATE emails go out on the sender's next run; DIGEST ones wait, then go out together.
CREATE TABLE email_queue (
    id            UUID PRIMARY KEY,
    user_id       UUID           NOT NULL,
    category      VARCHAR(30)    NOT NULL,
    delivery      VARCHAR(10)    NOT NULL,
    subject       VARCHAR(200)   NOT NULL,
    headline      VARCHAR(200)   NOT NULL,
    body          VARCHAR(1000),
    link          VARCHAR(300),
    action_text   VARCHAR(60),
    -- e.g. "conversation:{id}": at most one email per key per window.
    throttle_key  VARCHAR(120),
    status        VARCHAR(10)    NOT NULL,
    send_after    TIMESTAMPTZ    NOT NULL,
    attempts      INT            NOT NULL DEFAULT 0,
    last_error    VARCHAR(500),
    sent_at       TIMESTAMPTZ,
    created_at    TIMESTAMPTZ    NOT NULL,
    updated_at    TIMESTAMPTZ    NOT NULL,
    version       BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT chk_email_queue_delivery CHECK (delivery IN ('IMMEDIATE', 'DIGEST')),
    CONSTRAINT chk_email_queue_status CHECK (status IN ('PENDING', 'SENT', 'SKIPPED', 'FAILED'))
);

CREATE INDEX ix_email_queue_due ON email_queue (send_after) WHERE status = 'PENDING';
CREATE INDEX ix_email_queue_throttle ON email_queue (user_id, throttle_key, created_at) WHERE throttle_key IS NOT NULL;
