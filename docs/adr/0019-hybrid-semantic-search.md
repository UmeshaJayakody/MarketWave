# 0019. Semantic search: background embeddings, exact keywords first, fused ranking

- Status: Accepted
- Date: 2026-07-23

## Context

Buyers describe what they want ("something for a big family") in words that ads do not contain.
Full-text search cannot find those ads; vector similarity can. But nearest neighbours always
exist: a search for one ad's unique word, mixed with vector results, returned a page of
unrelated ads. Embedding also takes a model call per ad, which must not slow down indexing or
depend on the model being up. And vectors from different models cannot be compared.

## Decision

- **pgvector in the read model.** `ad_documents` gets `embedding vector(N)` (N from
  configuration, the same for every provider) with an HNSW index (cosine), plus the text it
  was made from and the model that made it. No separate vector store: filters, geo and vectors
  are one SQL query.
- **Embedding in the background.** The projection only records the text to embed (an edited
  text clears the vector). A leader-elected job embeds pending ads in batches through the
  guard. Ads are searchable by keywords at once and by meaning a few seconds later; a model
  change re-embeds everything, because stored vectors are tagged with their model.
- **Keywords stay exact.** A plain keyword search matches exactly, then by spelling (trigrams),
  and only when both find nothing, by meaning. The words left from a typed sentence
  (`smart=1`, like "family") describe rather than name, so they are ranked by keywords and
  meaning together. Results say which (`match`: EXACT, FUZZY, SEMANTIC, RELAXED).
- **Reciprocal rank fusion.** The best 100 full-text matches and the nearest 100 vectors, both
  under the same filters, are merged by summing 1 / (60 + rank) from each list. Ranks need no
  calibration between `ts_rank` and cosine distance, and an ad in both lists rises.
- **Near, not just nearest.** Vector candidates must be closer than a cosine distance of 0.45
  (configurable). Measured with nomic-embed-text, related queries sit below 0.4 and unrelated
  ones above 0.5, so gibberish finds nothing.
- **Filtered ANN.** Searches set `hnsw.iterative_scan = relaxed_order` (pgvector 0.8), so
  filters that discard many neighbours do not cut results short.
- Semantic results page by offset within the fused list (it is not a column to keyset on);
  query vectors are cached for an hour.

## Consequences

- With no embedding model, search behaves exactly as before Phase 7.
- The distance limit depends on the model and must be measured again when it changes.
- Fused results are capped at about 200, which is plenty for browsing but not for exhaustive
  lists; those use filters and keyset paging.
