-- Reviews & guides: MarketWave's own articles (vehicle reviews, buying guides, maintenance,
-- safety, news), written by staff. Unlike a store's blog they belong to no store. The body is
-- the same small Markdown subset as store posts and is never rendered as HTML.
CREATE TABLE guides (
    id              UUID         PRIMARY KEY,
    slug            VARCHAR(160) NOT NULL,
    title           VARCHAR(160) NOT NULL,
    excerpt         VARCHAR(300),
    body            TEXT         NOT NULL,
    cover_url       VARCHAR(500),
    category        VARCHAR(20)  NOT NULL,
    -- Optional: the make and model a review is about, to list matching ads beside it.
    brand_slug      VARCHAR(60),
    model_slug      VARCHAR(80),
    byline          VARCHAR(80)  NOT NULL,
    reading_minutes INT          NOT NULL,
    featured        BOOLEAN      NOT NULL DEFAULT FALSE,
    status          VARCHAR(20)  NOT NULL,
    published_at    TIMESTAMPTZ,
    author_id       UUID         NOT NULL,
    created_at      TIMESTAMPTZ  NOT NULL,
    updated_at      TIMESTAMPTZ  NOT NULL,
    version         BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT uq_guides_slug UNIQUE (slug),
    CONSTRAINT chk_guides_status CHECK (status IN ('DRAFT', 'PUBLISHED')),
    CONSTRAINT chk_guides_category CHECK (category IN ('REVIEW', 'BUYING_GUIDE', 'MAINTENANCE', 'SAFETY', 'NEWS'))
);

-- Readers only ever list published guides, newest first, all or by category.
CREATE INDEX ix_guides_published ON guides (published_at DESC) WHERE status = 'PUBLISHED';
CREATE INDEX ix_guides_category ON guides (category, published_at DESC) WHERE status = 'PUBLISHED';
