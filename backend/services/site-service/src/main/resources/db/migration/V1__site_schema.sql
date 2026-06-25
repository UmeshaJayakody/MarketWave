-- site-service: dealer stores, who may manage them, their websites and blogs.

-- Created by deploy/postgres/init for the service user; IF NOT EXISTS keeps this a no-op
-- there and sets them up in test databases.
CREATE EXTENSION IF NOT EXISTS citext;
CREATE EXTENSION IF NOT EXISTS pg_trgm;

CREATE TABLE stores (
    id              UUID PRIMARY KEY,
    -- The subdomain: {handle}.marketwave.lk. Case-insensitive and never reused.
    handle          CITEXT       NOT NULL,
    name            VARCHAR(80)  NOT NULL,
    tagline         VARCHAR(140),
    description     VARCHAR(2000),
    logo_url        VARCHAR(500),
    cover_url       VARCHAR(500),
    phone           VARCHAR(30),
    whatsapp        VARCHAR(30),
    email           VARCHAR(254),
    address         VARCHAR(200),
    city            VARCHAR(100),
    country         VARCHAR(2)   NOT NULL,
    latitude        DOUBLE PRECISION,
    longitude       DOUBLE PRECISION,
    -- [{"day":"MON","open":"08:30","close":"17:30"}, ...]; days missing are closed.
    opening_hours   JSONB        NOT NULL DEFAULT '[]',
    facebook_url    VARCHAR(300),
    instagram_url   VARCHAR(300),
    youtube_url     VARCHAR(300),
    tiktok_url      VARCHAR(300),
    status          VARCHAR(20)  NOT NULL,
    created_by      UUID         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    version         BIGINT       NOT NULL DEFAULT 0,

    CONSTRAINT uq_stores_handle UNIQUE (handle),
    CONSTRAINT chk_stores_status CHECK (status IN ('ACTIVE', 'SUSPENDED'))
);

CREATE INDEX ix_stores_name_trgm ON stores USING GIN (name gin_trgm_ops);
CREATE INDEX ix_stores_city ON stores (country, city);

-- Staff: OWNER (everything), MANAGER (profile, site, publishing), EDITOR (draft and blog only).
CREATE TABLE store_members (
    store_id   UUID        NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    user_id    UUID        NOT NULL,
    role       VARCHAR(20) NOT NULL,
    added_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (store_id, user_id),
    CONSTRAINT chk_store_members_role CHECK (role IN ('OWNER', 'MANAGER', 'EDITOR'))
);

CREATE INDEX ix_store_members_user ON store_members (user_id);

-- One website per store. The draft is what the editor changes (autosaved, optimistic
-- locking through version); publishing copies it into an immutable site_versions row.
CREATE TABLE sites (
    id                    UUID PRIMARY KEY,
    store_id              UUID        NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    draft                 JSONB       NOT NULL,
    draft_updated_by      UUID,
    published_version_id  UUID,
    published_at          TIMESTAMPTZ,
    created_at            TIMESTAMPTZ NOT NULL,
    updated_at            TIMESTAMPTZ NOT NULL,
    version               BIGINT      NOT NULL DEFAULT 0,
    CONSTRAINT uq_sites_store UNIQUE (store_id)
);

CREATE TABLE site_versions (
    id            UUID PRIMARY KEY,
    site_id       UUID         NOT NULL REFERENCES sites (id) ON DELETE CASCADE,
    number        INT          NOT NULL,
    document      JSONB        NOT NULL,
    note          VARCHAR(140),
    published_at  TIMESTAMPTZ  NOT NULL,
    published_by  UUID         NOT NULL,
    CONSTRAINT uq_site_versions_number UNIQUE (site_id, number)
);

ALTER TABLE sites ADD CONSTRAINT fk_sites_published_version
    FOREIGN KEY (published_version_id) REFERENCES site_versions (id);

-- Store blogs ("5 things to check before buying a reconditioned car").
CREATE TABLE blog_posts (
    id            UUID PRIMARY KEY,
    store_id      UUID         NOT NULL REFERENCES stores (id) ON DELETE CASCADE,
    slug          VARCHAR(160) NOT NULL,
    title         VARCHAR(160) NOT NULL,
    excerpt       VARCHAR(300),
    -- Plain text with a small Markdown subset (paragraphs, ## headings, - lists, **bold**),
    -- rendered without HTML: no markup from authors ever reaches the page.
    body          TEXT         NOT NULL,
    cover_url     VARCHAR(500),
    status        VARCHAR(20)  NOT NULL,
    published_at  TIMESTAMPTZ,
    author_id     UUID         NOT NULL,
    created_at    TIMESTAMPTZ  NOT NULL,
    updated_at    TIMESTAMPTZ  NOT NULL,
    version       BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_blog_posts_slug UNIQUE (store_id, slug),
    CONSTRAINT chk_blog_posts_status CHECK (status IN ('DRAFT', 'PUBLISHED'))
);

CREATE INDEX ix_blog_posts_published ON blog_posts (store_id, published_at DESC) WHERE status = 'PUBLISHED';
