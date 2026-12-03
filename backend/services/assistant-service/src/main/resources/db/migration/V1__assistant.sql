-- Ask MarketWave: chats (an account's for 90 days, an anonymous visitor's for a day) and what
-- the assistant can quote (MarketWave's help and published guides, in pieces, found by their
-- words and by meaning). The vector extension is created by deploy/postgres/init for the
-- service user; IF NOT EXISTS for test databases.
CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE assistant_conversations (
    id           UUID         PRIMARY KEY,
    -- Whose chat: an account, or the key made from an anonymous visitor's browser id.
    user_id      UUID,
    visitor_key  VARCHAR(64),
    title        VARCHAR(120) NOT NULL,
    created_at   TIMESTAMPTZ  NOT NULL,
    updated_at   TIMESTAMPTZ  NOT NULL,
    expires_at   TIMESTAMPTZ  NOT NULL,
    CONSTRAINT ck_assistant_conversations_owner CHECK ((user_id IS NULL) <> (visitor_key IS NULL))
);

-- An account's chats, latest first; the daily purge.
CREATE INDEX ix_assistant_conversations_user ON assistant_conversations (user_id, updated_at DESC) WHERE user_id IS NOT NULL;
CREATE INDEX ix_assistant_conversations_expiry ON assistant_conversations (expires_at);

CREATE TABLE assistant_messages (
    id                UUID        PRIMARY KEY,
    conversation_id   UUID        NOT NULL REFERENCES assistant_conversations (id) ON DELETE CASCADE,
    role              VARCHAR(10) NOT NULL CHECK (role IN ('USER', 'ASSISTANT')),
    content           TEXT        NOT NULL,
    -- What the tools found, shown under the answer again when the chat is reopened.
    cards             JSONB       NOT NULL DEFAULT '[]',
    tools             TEXT[]      NOT NULL DEFAULT '{}',
    -- Who wrote an answer ("ollama:qwen2.5:1.5b", or "offline": search and help without a model) and what it cost.
    model             VARCHAR(100),
    prompt_tokens     INT,
    completion_tokens INT,
    offline           BOOLEAN     NOT NULL DEFAULT FALSE,
    created_at        TIMESTAMPTZ NOT NULL
);

CREATE INDEX ix_assistant_messages_conversation ON assistant_messages (conversation_id, created_at);

CREATE TABLE knowledge_chunks (
    id               BIGSERIAL    PRIMARY KEY,
    source           VARCHAR(10)  NOT NULL CHECK (source IN ('HELP', 'GUIDE')),
    -- "help:posting-ads", "guide:{uuid}": one article, cut into pieces by heading.
    article_key      VARCHAR(120) NOT NULL,
    title            VARCHAR(200) NOT NULL,
    href             VARCHAR(300) NOT NULL,
    heading          VARCHAR(200),
    chunk_index      INT          NOT NULL,
    content          TEXT         NOT NULL,
    -- An unchanged piece keeps its vector when its article is synced again.
    content_hash     CHAR(64)     NOT NULL,
    search_vector    TSVECTOR     GENERATED ALWAYS AS (to_tsvector('english', content)) STORED,
    embedding        vector(${embeddingDimensions}),
    embedding_model  VARCHAR(100),
    updated_at       TIMESTAMPTZ  NOT NULL,
    CONSTRAINT uq_knowledge_chunks_piece UNIQUE (article_key, chunk_index)
);

CREATE INDEX ix_knowledge_chunks_text ON knowledge_chunks USING GIN (search_vector);
CREATE INDEX ix_knowledge_chunks_embedding ON knowledge_chunks USING hnsw (embedding vector_cosine_ops);
-- The embedding job's backlog.
CREATE INDEX ix_knowledge_chunks_unembedded ON knowledge_chunks (id) WHERE embedding IS NULL;
