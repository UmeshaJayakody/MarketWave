-- commerce-service: what posting an ad costs, who has slots left, and payments.

-- Free ads per month and the price of a paid slot, per country and category. A rule applies
-- from the first day of its month until a newer one takes over, so price changes are scheduled
-- ahead. A null category is the country's default.
CREATE TABLE pricing_rules (
    id                  UUID PRIMARY KEY,
    country             VARCHAR(2)     NOT NULL,
    category_id         INT,
    effective_from      DATE           NOT NULL,
    free_ads_per_month  INT            NOT NULL,
    slot_price          NUMERIC(14, 2) NOT NULL,
    currency            VARCHAR(3)     NOT NULL,
    created_at          TIMESTAMPTZ    NOT NULL,
    updated_at          TIMESTAMPTZ    NOT NULL,
    version             BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT uq_pricing_rules UNIQUE NULLS NOT DISTINCT (country, category_id, effective_from),
    CONSTRAINT chk_pricing_rules_month CHECK (EXTRACT(DAY FROM effective_from) = 1),
    CONSTRAINT chk_pricing_rules_values CHECK (free_ads_per_month >= 0 AND slot_price > 0)
);

-- Paid slots a person has left, per category (slots cost different amounts per category).
-- The row is locked while a slot is decided, so two ads submitted at the same moment cannot
-- both take the last free slot or the last credit.
CREATE TABLE slot_wallets (
    user_id      UUID         NOT NULL,
    category_id  INT          NOT NULL,
    credits      INT          NOT NULL DEFAULT 0,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (user_id, category_id),
    CONSTRAINT chk_slot_wallets_credits CHECK (credits >= 0)
);

-- Every change to a wallet's credits, for statements and audits; the wallet holds the total.
CREATE TABLE credit_ledger (
    id           UUID PRIMARY KEY,
    user_id      UUID         NOT NULL,
    category_id  INT          NOT NULL,
    change       INT          NOT NULL,
    reason       VARCHAR(20)  NOT NULL,
    payment_id   UUID,
    ad_id        UUID,
    created_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT chk_credit_ledger_reason CHECK (reason IN ('PURCHASE', 'RESERVED', 'RELEASED'))
);

CREATE INDEX ix_credit_ledger_user ON credit_ledger (user_id, created_at DESC);

-- The slot behind each submission of an ad. An ad has at most one open reservation (held, or
-- waiting for payment): submitting it again finds that one instead of taking a second slot.
-- Renewing an expired ad opens a new one.
CREATE TABLE slot_reservations (
    id           UUID PRIMARY KEY,
    ad_id        UUID         NOT NULL,
    user_id      UUID         NOT NULL,
    category_id  INT          NOT NULL,
    country      VARCHAR(2)   NOT NULL,
    status       VARCHAR(12)  NOT NULL,
    source       VARCHAR(10),
    -- The month a free slot counts against.
    period       DATE,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    version      BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT chk_slot_reservations_status CHECK (status IN ('RESERVED', 'CONSUMED', 'RELEASED', 'REJECTED')),
    CONSTRAINT chk_slot_reservations_source CHECK (source IS NULL OR source IN ('FREE', 'CREDIT'))
);

CREATE UNIQUE INDEX uq_slot_reservations_open ON slot_reservations (ad_id) WHERE status IN ('RESERVED', 'REJECTED');

-- Free slots used this month, per category; ads waiting for a paid slot.
CREATE INDEX ix_slot_reservations_free ON slot_reservations (user_id, category_id, period)
    WHERE source = 'FREE' AND status IN ('RESERVED', 'CONSUMED');
CREATE INDEX ix_slot_reservations_waiting ON slot_reservations (user_id, category_id, updated_at) WHERE status = 'REJECTED';

CREATE TABLE payments (
    id                 UUID PRIMARY KEY,
    user_id            UUID           NOT NULL,
    category_id        INT            NOT NULL,
    product            VARCHAR(30)    NOT NULL,
    quantity           INT            NOT NULL,
    amount             NUMERIC(14, 2) NOT NULL,
    currency           VARCHAR(3)     NOT NULL,
    gateway            VARCHAR(20)    NOT NULL,
    status             VARCHAR(12)    NOT NULL,
    -- From the client's Idempotency-Key header: retrying the same purchase returns the same payment.
    idempotency_key    VARCHAR(100)   NOT NULL,
    request_hash       VARCHAR(64)    NOT NULL,
    gateway_reference  VARCHAR(100),
    failure_reason     VARCHAR(200),
    completed_at       TIMESTAMPTZ,
    created_at         TIMESTAMPTZ    NOT NULL,
    updated_at         TIMESTAMPTZ    NOT NULL,
    version            BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT uq_payments_idempotency UNIQUE (user_id, idempotency_key),
    CONSTRAINT chk_payments_status CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED', 'CANCELLED')),
    CONSTRAINT chk_payments_amount CHECK (amount > 0 AND quantity > 0)
);

CREATE INDEX ix_payments_user ON payments (user_id, created_at DESC);

-- Every notification a gateway sent us, as received, whatever we made of it.
CREATE TABLE payment_webhook_events (
    id               UUID PRIMARY KEY,
    gateway          VARCHAR(20)  NOT NULL,
    payment_id       UUID,
    payload          JSONB        NOT NULL,
    signature_valid  BOOLEAN      NOT NULL,
    outcome          VARCHAR(30)  NOT NULL,
    received_at      TIMESTAMPTZ  NOT NULL
);

CREATE INDEX ix_payment_webhook_events_payment ON payment_webhook_events (payment_id, received_at);
