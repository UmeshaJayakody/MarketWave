-- Pre-orders: reservations become registrations for a dealer's vehicle on its way, with a
-- number of places, stages the dealer edits, per-person progress and recorded deposits.

-- The listing copy learns which ads are pre-orders, and when they should arrive.
ALTER TABLE listings
    ADD COLUMN availability     VARCHAR(10) NOT NULL DEFAULT 'IN_STOCK',
    ADD COLUMN expected_arrival DATE;

CREATE INDEX ix_listings_owner_preorders ON listings (owner_id) WHERE availability = 'PRE_ORDER';

-- "enabled" was "taking reservations"; now it is the dealer's switch for registration.
ALTER TABLE preorder_settings RENAME COLUMN enabled TO open;
ALTER TABLE preorder_settings
    ADD COLUMN places INT NOT NULL DEFAULT 10,
    ADD CONSTRAINT chk_preorder_settings_places CHECK (places BETWEEN 1 AND 500);

-- The stages of one ad, in order. None means the defaults.
CREATE TABLE preorder_stages (
    ad_id      UUID        NOT NULL REFERENCES preorder_settings (ad_id) ON DELETE CASCADE,
    position   INT         NOT NULL,
    stage_key  VARCHAR(40) NOT NULL,
    label      VARCHAR(40) NOT NULL,
    PRIMARY KEY (ad_id, position),
    CONSTRAINT uq_preorder_stages_key UNIQUE (ad_id, stage_key)
);

-- Old reservations: anything still open is an active registration, a declined one was removed.
ALTER TABLE preorders DROP CONSTRAINT chk_preorders_status;
DROP INDEX uq_preorders_open;
UPDATE preorders SET status = CASE status WHEN 'REJECTED' THEN 'REMOVED' WHEN 'CANCELLED' THEN 'CANCELLED' ELSE 'ACTIVE' END;

ALTER TABLE preorders
    ALTER COLUMN status TYPE VARCHAR(10),
    ADD COLUMN email              VARCHAR(254),
    -- The default is the first default stage, so old reservations start at "Registered".
    ADD COLUMN stage_key          VARCHAR(40)    NOT NULL DEFAULT 'registered',
    -- A deposit paid to the dealer directly, as the dealer recorded it.
    ADD COLUMN deposit_amount     NUMERIC(14, 2),
    ADD COLUMN deposit_reference  VARCHAR(60),
    ADD COLUMN deposit_paid_on    DATE,
    ADD COLUMN closed_reason      VARCHAR(300),
    ADD COLUMN closed_at          TIMESTAMPTZ,
    ADD CONSTRAINT chk_preorders_status CHECK (status IN ('ACTIVE', 'COMPLETED', 'CANCELLED', 'REMOVED'));

-- One active registration per buyer per ad.
CREATE UNIQUE INDEX uq_preorders_active ON preorders (ad_id, buyer_id) WHERE status = 'ACTIVE';
CREATE INDEX ix_preorders_ad ON preorders (ad_id, status);

ALTER TABLE preorder_messages ADD COLUMN broadcast BOOLEAN NOT NULL DEFAULT FALSE;

-- Each registration's history.
CREATE TABLE preorder_updates (
    id           UUID PRIMARY KEY,
    preorder_id  UUID          NOT NULL REFERENCES preorders (id) ON DELETE CASCADE,
    kind         VARCHAR(12)   NOT NULL,
    stage_key    VARCHAR(40),
    -- The stage's name when it happened; the dealer may rename it later.
    stage_label  VARCHAR(40),
    note         VARCHAR(500),
    actor_id     UUID          NOT NULL,
    at           TIMESTAMPTZ   NOT NULL,
    CONSTRAINT chk_preorder_updates_kind CHECK (kind IN ('REGISTERED', 'STAGE', 'DEPOSIT', 'CANCELLED', 'REMOVED'))
);

CREATE INDEX ix_preorder_updates_preorder ON preorder_updates (preorder_id, at);

-- Old reservations get their first line of history.
INSERT INTO preorder_updates (id, preorder_id, kind, stage_key, stage_label, actor_id, at)
SELECT gen_random_uuid(), id, 'REGISTERED', 'registered', 'Registered', buyer_id, created_at FROM preorders;
