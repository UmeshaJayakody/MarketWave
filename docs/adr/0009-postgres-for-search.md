# 0009. PostgreSQL (FTS + PostGIS + pgvector) for search

- Status: Accepted
- Date: 2026-05-22

## Context

Search needs structured filters, radius and map-bounds queries, text search with typo tolerance, and semantic
similarity. Elasticsearch/OpenSearch would cover most of this but adds a large cluster to operate.

## Decision

search-service keeps a denormalized read model in its own Postgres database: B-tree indexes for filters, `tsvector`
with GIN for full-text, `pg_trgm` for suggestions, PostGIS `geography` with GiST for location, and pgvector (HNSW) for
embeddings. Keyword and vector results are merged with Reciprocal Rank Fusion.

## Consequences

- One technology for all search needs at this scale, with transactional consistency inside the read model.
- Because search is behind its own service and fed by events, the read model can move to OpenSearch later without
  changing any other service.
