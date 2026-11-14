# 0027. Comparing two vehicles: facts read live, one stored write-up per pair, a hosted model

- Status: Accepted
- Date: 2026-10-27

## Context

Buyers often end up choosing between two ads. Putting them side by side is plain data work, but
an AI write-up of which is the better buy (and for whom, and what to check) adds what a table
can't. A write-up is slow and costs a model call, many visitors open the same pairs, and ads change
(a price drop, a sale) while a write-up is stored. It must never invent numbers or pin a difference
on the wrong vehicle. The local model (qwen2.5:1.5b on a CPU) takes about 20 seconds and makes
mistakes a larger model doesn't. The owner also asked whether to move the AI parts to LangGraph,
Pinecone and Text-to-SQL.

## Decision

- **In search-service.** Its read model already holds every ad's facts, sold ones included
  (tombstones keep their columns), the price insights, and the AI guard. The gateway sends
  `/api/v1/compare/**` there; no new service.
- **The facts are always read live.** Each request reads both ads and works out the differences in
  code: price, year, mileage, condition, features (each with the better side) and engine size
  (noted, with no better side). Only the same kind of vehicle compares (`DIFFERENT_TYPES`); the same
  ad twice is `SAME_AD`. A sold or removed ad shows as no longer for sale, with live ones like it
  to compare with instead (same make and model first, then the same kind).
- **One write-up per pair, stored for 30 days.** `ad_comparisons` has one row per pair (the two IDs
  ordered as strings, so A vs B is B vs A). The row is the lock: starting a write-up is
  `INSERT ... ON CONFLICT DO UPDATE ... WHERE` the stored one may be replaced (none, failed more
  than 2 minutes ago, expired, written before either ad's latest event, or stuck generating for
  more than 5 minutes), so a hundred visitors opening a new pair start one model call. Staleness is
  worked out on read by comparing the event times stored with the write-up against the ads' own,
  so the projection knows nothing about comparisons.
- **Written in the background.** The page shows the facts at once; the browser starts the write-up
  (`POST .../write-up`, no account needed, 10 new pairs per visitor an hour in Redis) and looks
  every few seconds while it is being written. The call runs on a virtual thread through
  `AiGuard` ("search.compare", 2 minutes). No model: the facts and differences alone.
- **Kept to the facts.** The model gets a brief built from the two ads and the differences, told
  from each vehicle's side ("better than the other: 2 years newer"), and answers in a fixed JSON
  shape (summary, each vehicle's pros, cons, who it suits and what to check, general knowledge,
  a verdict with its reason). Before storing: every number in it must be in the brief; a pro or con
  that contradicts a known difference is dropped; placeholder labels become the vehicles' names;
  two tries, then FAILED. General knowledge about a model is kept apart and labelled as not from
  the ads. The page says the write-up is AI-written, by which model and when; signed-in visitors
  report it, and three reports have it written again.
- **The model: Spring AI behind the guard, a hosted one for real use.** The provider is
  configuration (ADR 0018): GitHub Models (OpenAI-compatible) for development, set in the
  git-ignored `deploy/.env.ai`; a paid OpenAI-compatible API in production; the local Ollama model
  stays for trying it offline. Not adopted: an agent graph (LangGraph), because this is one
  structured call with checks around it; Pinecone, because pgvector keeps the vectors in the same
  query as the filters, with nothing to keep in sync; Text-to-SQL, because a model writing queries
  against the database is a risk the typed-sentence reader already avoids by mapping to checked
  filters. A chatbot, later, calls read-only APIs as tools.

## Consequences

- The first visitor to a pair waits for the write-up (seconds on a hosted model, about 20 on the
  CPU one), with the facts there meanwhile; everyone after reads the stored one.
- A model is paid per write-up, but about once per pair a month, plus when an ad changes.
- The checks catch invented numbers and wrongly placed differences, not every wrong sentence; the
  label, the model's name and reports cover the rest.
- The per-visitor limit trusts the forwarded address; trusting only the proxy's
  `X-Forwarded-For` is production-readiness work.
