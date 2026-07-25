-- Reservations ("preorders"): a buyer asks to reserve a vehicle, often stock still on its way.

-- Whether the seller takes reservations for an ad, with an optional note ("Arriving in March").
CREATE TABLE preorder_settings (
    ad_id       UUID PRIMARY KEY,
    enabled     BOOLEAN       NOT NULL,
    note        VARCHAR(200),
    updated_at  TIMESTAMPTZ   NOT NULL
);

CREATE TABLE preorders (
    id               UUID PRIMARY KEY,
    ad_id            UUID           NOT NULL,
    seller_id        UUID           NOT NULL,
    buyer_id         UUID           NOT NULL,
    buyer_name       VARCHAR(80)    NOT NULL,
    -- The ad as it was when reserved.
    title            VARCHAR(200)   NOT NULL,
    slug             VARCHAR(220)   NOT NULL,
    image_url        VARCHAR(500),
    phone            VARCHAR(30)    NOT NULL,
    message          VARCHAR(1000),
    offer_amount     NUMERIC(14, 2),
    currency         VARCHAR(3),
    status           VARCHAR(12)    NOT NULL,
    -- From the client's Idempotency-Key header: sending the same request again returns the same reservation.
    idempotency_key  VARCHAR(100)   NOT NULL,
    created_at       TIMESTAMPTZ    NOT NULL,
    updated_at       TIMESTAMPTZ    NOT NULL,
    version          BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT uq_preorders_idempotency UNIQUE (buyer_id, idempotency_key),
    CONSTRAINT chk_preorders_status CHECK (status IN ('NEW', 'CONTACTED', 'ACCEPTED', 'REJECTED', 'CANCELLED'))
);

-- One open reservation per buyer per ad.
CREATE UNIQUE INDEX uq_preorders_open ON preorders (ad_id, buyer_id) WHERE status IN ('NEW', 'CONTACTED', 'ACCEPTED');
CREATE INDEX ix_preorders_seller ON preorders (seller_id, created_at DESC);
CREATE INDEX ix_preorders_buyer ON preorders (buyer_id, created_at DESC);

CREATE TABLE preorder_messages (
    id           UUID PRIMARY KEY,
    preorder_id  UUID           NOT NULL REFERENCES preorders (id) ON DELETE CASCADE,
    sender_id    UUID           NOT NULL,
    body         VARCHAR(2000)  NOT NULL,
    sent_at      TIMESTAMPTZ    NOT NULL
);

CREATE INDEX ix_preorder_messages_thread ON preorder_messages (preorder_id, sent_at);
