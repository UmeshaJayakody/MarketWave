-- Comparisons of two ads: the AI write-up for a pair, kept for a month and shared by everyone who
-- opens that pair (in either order), written again sooner when either ad changes. The facts
-- beside it are always read live from ad_documents; only the write-up is stored.
CREATE TABLE ad_comparisons (
    -- The two ads ordered by their IDs as text, so A vs B and B vs A are one row.
    ad_a            UUID          NOT NULL,
    ad_b            UUID          NOT NULL,
    status          VARCHAR(12)   NOT NULL,
    content         JSONB,
    model           VARCHAR(120),
    prompt_version  INT           NOT NULL,
    -- The ads' source_event_at when the write-up was started: a newer event means it's out of date.
    a_event_at      TIMESTAMPTZ   NOT NULL,
    b_event_at      TIMESTAMPTZ   NOT NULL,
    -- When the current attempt started; it also tells a finished job it still owns the row.
    started_at      TIMESTAMPTZ   NOT NULL,
    written_at      TIMESTAMPTZ,
    expires_at      TIMESTAMPTZ,
    error           VARCHAR(200),
    views           INT           NOT NULL DEFAULT 0,
    reports         INT           NOT NULL DEFAULT 0,
    PRIMARY KEY (ad_a, ad_b),
    CONSTRAINT chk_ad_comparisons_status CHECK (status IN ('GENERATING', 'READY', 'FAILED', 'STALE'))
);

-- "Popular comparisons": the most viewed written ones.
CREATE INDEX ix_ad_comparisons_popular ON ad_comparisons (views DESC) WHERE status = 'READY';
CREATE INDEX ix_ad_comparisons_ad_b ON ad_comparisons (ad_b);

-- Who reported a write-up (one report each); enough reports and it's written again.
CREATE TABLE ad_comparison_reports (
    ad_a         UUID          NOT NULL,
    ad_b         UUID          NOT NULL,
    reporter_id  UUID          NOT NULL,
    reason       VARCHAR(20)   NOT NULL,
    created_at   TIMESTAMPTZ   NOT NULL,
    PRIMARY KEY (ad_a, ad_b, reporter_id),
    FOREIGN KEY (ad_a, ad_b) REFERENCES ad_comparisons (ad_a, ad_b) ON DELETE CASCADE
);
