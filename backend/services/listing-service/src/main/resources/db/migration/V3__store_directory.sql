-- listing-service's own copy of dealer stores and who may post ads for them, kept up to date
-- from site-service events (event-carried state transfer). Creating an ad for a store is
-- checked against this table, so it never waits on site-service.
CREATE TABLE stores (
    id          UUID PRIMARY KEY,
    handle      VARCHAR(40)  NOT NULL,
    name        VARCHAR(80)  NOT NULL,
    logo_url    VARCHAR(500),
    city        VARCHAR(100),
    updated_at  TIMESTAMPTZ  NOT NULL
);

CREATE TABLE store_members (
    store_id  UUID        NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    user_id   UUID        NOT NULL,
    role      VARCHAR(20) NOT NULL,
    PRIMARY KEY (store_id, user_id)
);

CREATE INDEX ix_store_members_user ON store_members (user_id);
