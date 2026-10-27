-- commerce-service's own copy of listings (from listing events, applied in event-time order):
-- who owns which ad and whether it is live. Auctions and preorders check it; nothing here
-- calls listing-service.
CREATE TABLE listings (
    ad_id            UUID PRIMARY KEY,
    owner_id         UUID           NOT NULL,
    store_id         UUID,
    title            VARCHAR(200)   NOT NULL,
    slug             VARCHAR(220)   NOT NULL,
    price            NUMERIC(14, 2),
    currency         VARCHAR(3),
    image_url        VARCHAR(500),
    live             BOOLEAN        NOT NULL,
    source_event_at  TIMESTAMPTZ    NOT NULL
);

CREATE INDEX ix_listings_owner ON listings (owner_id);

-- An auction for one ad. Bids change current_price, the leader and bid_count under the row's
-- version (optimistic locking): two bids that read the same price cannot both win.
CREATE TABLE auctions (
    id              UUID PRIMARY KEY,
    ad_id           UUID           NOT NULL,
    seller_id       UUID           NOT NULL,
    title           VARCHAR(200)   NOT NULL,
    slug            VARCHAR(220)   NOT NULL,
    image_url       VARCHAR(500),
    currency        VARCHAR(3)     NOT NULL,
    start_price     NUMERIC(14, 2) NOT NULL,
    reserve_price   NUMERIC(14, 2),
    min_increment   NUMERIC(14, 2) NOT NULL,
    starts_at       TIMESTAMPTZ    NOT NULL,
    -- Moves later when a bid arrives in the last minutes (anti-sniping).
    ends_at         TIMESTAMPTZ    NOT NULL,
    status          VARCHAR(10)    NOT NULL,
    current_price   NUMERIC(14, 2),
    leader_id       UUID,
    leader_name     VARCHAR(80),
    bid_count       INT            NOT NULL DEFAULT 0,
    outcome         VARCHAR(20),
    ended_at        TIMESTAMPTZ,
    created_at      TIMESTAMPTZ    NOT NULL,
    updated_at      TIMESTAMPTZ    NOT NULL,
    version         BIGINT         NOT NULL DEFAULT 0,

    CONSTRAINT chk_auctions_status CHECK (status IN ('OPEN', 'ENDED', 'CANCELLED')),
    CONSTRAINT chk_auctions_outcome CHECK (outcome IS NULL OR outcome IN ('SOLD', 'RESERVE_NOT_MET', 'NO_BIDS')),
    CONSTRAINT chk_auctions_prices CHECK (start_price > 0 AND min_increment > 0
        AND (reserve_price IS NULL OR reserve_price >= start_price)),
    CONSTRAINT chk_auctions_window CHECK (ends_at > starts_at)
);

-- At most one open auction per ad; the closer finds the ones that are due.
CREATE UNIQUE INDEX uq_auctions_open_per_ad ON auctions (ad_id) WHERE status = 'OPEN';
CREATE INDEX ix_auctions_due ON auctions (ends_at) WHERE status = 'OPEN';
CREATE INDEX ix_auctions_ad ON auctions (ad_id, created_at DESC);
CREATE INDEX ix_auctions_seller ON auctions (seller_id, created_at DESC);

CREATE TABLE bids (
    id             UUID PRIMARY KEY,
    auction_id     UUID           NOT NULL REFERENCES auctions (id) ON DELETE CASCADE,
    bidder_id      UUID           NOT NULL,
    bidder_name    VARCHAR(80)    NOT NULL,
    amount         NUMERIC(14, 2) NOT NULL,
    -- Chosen by the bidder's browser: a retried bid returns the original instead of bidding twice.
    client_bid_id  UUID           NOT NULL,
    placed_at      TIMESTAMPTZ    NOT NULL,

    CONSTRAINT uq_bids_client UNIQUE (bidder_id, client_bid_id)
);

CREATE INDEX ix_bids_auction ON bids (auction_id, amount DESC);
CREATE INDEX ix_bids_bidder ON bids (bidder_id, placed_at DESC);
