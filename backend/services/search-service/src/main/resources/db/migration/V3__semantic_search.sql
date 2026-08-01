-- Semantic search: each live ad's text as a vector (pgvector), made in the background by the
-- configured embedding model. Keyword and vector matches are ranked together at query time.
-- Created by deploy/postgres/init for the service user; IF NOT EXISTS for test databases.
CREATE EXTENSION IF NOT EXISTS vector;

ALTER TABLE ad_documents
    -- What the vector was made from; a change of text (an edited ad) clears the vector.
    ADD COLUMN embedding_input  TEXT,
    ADD COLUMN embedding        vector(${embeddingDimensions}),
    -- Vectors from different models are not comparable: searches only use the current model's.
    ADD COLUMN embedding_model  VARCHAR(100),
    ADD COLUMN embedded_at      TIMESTAMPTZ;

-- Nearest neighbours by cosine distance. HNSW rather than IVFFlat: it needs no training data,
-- so it works from the first ad, and keeps good recall as ads come and go.
CREATE INDEX ix_ad_documents_embedding ON ad_documents USING hnsw (embedding vector_cosine_ops) WHERE live;
-- The backlog the embedding job works through, newest ads first.
CREATE INDEX ix_ad_documents_unembedded ON ad_documents (published_at DESC) WHERE live AND embedding IS NULL;
