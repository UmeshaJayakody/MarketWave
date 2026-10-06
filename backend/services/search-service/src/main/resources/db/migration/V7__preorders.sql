-- Pre-order ads: a dealer's vehicle on its way, which buyers register for in commerce-service.

ALTER TABLE ad_documents
    ADD COLUMN availability     VARCHAR(10) NOT NULL DEFAULT 'IN_STOCK',
    ADD COLUMN expected_arrival DATE,
    ADD COLUMN origin_country   VARCHAR(2);

CREATE INDEX ix_ad_documents_preorders ON ad_documents (published_at DESC) WHERE live AND availability = 'PRE_ORDER';

-- How many places a pre-order has and how many are taken, from commerce-service's
-- PreorderCapacityChanged. A table of its own: commerce can report it before this service has
-- indexed the ad, and the two topics are consumed independently.
CREATE TABLE preorder_capacity (
    ad_id            UUID PRIMARY KEY,
    places           INT         NOT NULL,
    registered       INT         NOT NULL,
    open             BOOLEAN     NOT NULL,
    source_event_at  TIMESTAMPTZ NOT NULL
);

ALTER TABLE saved_searches ADD COLUMN availability VARCHAR(10);
