# Runbook

How to run MarketWave in production, keep it healthy, and what to do when an alert fires. The
decisions behind it are in [ADR 0030](adr/0030-production-hardening.md).

## What runs

| Part | Port | Needs |
|------|------|-------|
| `frontend` (Next.js) | 3000 | the gateway |
| `api-gateway` | 8080 (the only public API port) | Redis, Eureka, identity's keys |
| `config-server`, `discovery-server` | 8888, 8761 | |
| identity, listing, search, site, chat, commerce, notification, station, rental, assistant | 8081–8090 | Postgres (one database each), Kafka, Redis (most) |
| Postgres 16 + PostGIS + pgvector | 5432 | |
| Kafka (KRaft), Redis, object storage (S3 API) | 9092, 6379, 9000 | |
| Prometheus, Grafana (`--profile observability`) | 9090, 3001 | |

Only the TLS proxy (in front of the frontend and the gateway) is reachable from the internet. Services trust the
gateway's `X-MarketWave-Client` header and the gateway trusts forwarded addresses from the private network only
([ADR 0029](adr/0029-trusted-client-address.md)), so nothing but the proxy may face the internet.

## Before the first production start

Run every Spring service with `SPRING_PROFILES_ACTIVE=prod` (plus `json-logs`). With `prod`, a service **refuses to
start** while any of these still has its development value, and says which:

| Setting | Environment variable(s) |
|---------|-------------------------|
| database passwords | `IDENTITY_DB_PASSWORD`, `LISTING_DB_PASSWORD`, … one per service, and `POSTGRES_PASSWORD` |
| Redis | `REDIS_PASSWORD` |
| object storage | `S3_ACCESS_KEY`, `S3_SECRET_KEY` |
| identity's signing-key encryption | `JWT_KEY_ENCRYPTION_SECRET` (long and random; losing it means new keys and everyone signs in again) |
| the first administrator | `BOOTSTRAP_ADMIN_PASSWORD` |
| dealer-site refreshes | `REVALIDATE_SECRET`, the same value for site-service and the frontend |
| payments | `PAYMENT_GATEWAY=PAYHERE`, `PAYHERE_MERCHANT_ID`, `PAYHERE_MERCHANT_SECRET`, `PUBLIC_API_URL` |
| the session cookie | `REFRESH_COOKIE_SECURE=true` (HTTPS only) |

Also: `FRONTEND_ORIGIN` and `DEALER_SITE_ORIGIN_PATTERN` (browser origins the gateway allows), `TRUSTED_PROXIES` if
the proxies aren't on private addresses, `NEXT_PUBLIC_API_URL`, `NEXT_PUBLIC_ROOT_DOMAIN` and
`NEXT_PUBLIC_MEDIA_ORIGINS` for the frontend (its content security policy is built from them), mail (`MAIL_*`), and
the AI model (`AI_CHAT_PROVIDER=openai`, `OPENAI_API_KEY`, `OPENAI_CHAT_MODEL`, `SPRING_AI_OPENAI_BASE_URL` for
another OpenAI-compatible API; see `deploy/.env.ai.example`).

## Capacity

- **Database connections.** Each service's pool holds at most 8 (`DB_POOL_SIZE`), 2 when quiet; Postgres allows 200
  (`max_connections`). Eleven services use at most 88, so there is room for a second replica of several of them.
  Each extra replica adds 8; past about 20 replicas in all, put PgBouncer (transaction pooling) in front of
  Postgres rather than raising `max_connections`.
- **Rate limits.** 20 requests a second per visitor at the gateway (bursts of 40); sign-in and sign-up much less.
- **The assistant.** 20 questions a day per anonymous address, 100 per account, and a site-wide budget of
  2,000,000 tokens a day (`marketwave.assistant.daily-token-budget`); past the budget, answers are offline ones.
- **Measured** (one Windows laptop running everything, 2026-10-28; `deploy/k6`): 30 visitors browsing (about 80
  requests a second), none failed, 95% of searches in 15 ms and of pages in 21 ms; six bidders racing on one
  auction, 60 bids in 2 seconds, none lost.

## Monitoring

Grafana's **MarketWave** dashboard (provisioned from `deploy/observability/grafana/dashboards`) shows, by service:
requests, the share of server errors, the 95th percentile response time, gateway routes, database connections in use
and waiting, heap, events waiting for Kafka, AI calls by outcome, and the assistant's questions and tokens. The
gateway serves its metrics only to the private network.

Prometheus's alerts (`deploy/observability/alerts.yml`), and what to check first:

| Alert | Check |
|-------|-------|
| ServiceDown | the container's logs; its `/actuator/health`; Eureka (http://discovery-server:8761) |
| ManyServerErrors | the service's log by correlation ID (every response carries `X-Correlation-Id`); a dependency's circuit breaker |
| SlowAnswers | DatabasePoolWaiting, slow queries (`pg_stat_activity`), AI timeouts |
| OutboxBackingUp | Kafka is up; the outbox relay runs on one replica (ShedLock): its log |
| DatabasePoolWaiting | slow or locked queries first; then `DB_POOL_SIZE`, within `max_connections` |
| HeapAlmostFull | take a heap dump before restarting; the memory limit and `MaxRAMPercentage` |
| AiModelFailing | the provider's status and the key. The site keeps working: search uses rules and keywords, comparisons show their facts, the assistant answers offline |
| AssistantBudgetNearlySpent | whether the per-visitor limits hold; raise the budget only on purpose |

## Backups and restore

- **Postgres** holds everything that matters, one database per service. Nightly, per database:
  `pg_dump -Fc -U postgres -d listing_db > listing_db-$(date +%F).dump` (or all of them with a loop over
  `\l`), kept 30 days, copied off the machine. Restore one service:
  `pg_restore -c -U postgres -d listing_db listing_db-2026-11-01.dump`, then restart it. Its events since the dump
  are lost; others' read models catch up from later events.
- **Object storage** (photos, logos): sync the bucket nightly to another bucket or disk.
- **Redis** holds caches, limits and live sessions' fan-out: nothing to restore (keep its AOF for restarts).
- **Kafka** carries events between services; the outbox rows stay in each database, so a lost broker loses no
  event that wasn't yet published.
- **Search's read model** can be rebuilt from listing-service's events, but restoring `search_db` is faster.

## Secrets

- Identity's signing keys rotate by themselves (every 30 days; the old one keeps verifying until its tokens expire).
  Changing `JWT_KEY_ENCRYPTION_SECRET` makes the stored keys unreadable: new keys are made and everyone signs in
  again.
- A database password: set the new one in Postgres, update the service's variable, restart it.
- Leaked `REVALIDATE_SECRET`: change it on site-service and the frontend together.

## Load tests

`deploy/k6/browse.js` and `deploy/k6/bidding.js` run with the `grafana/k6` image (commands at the top of each).
Run them from inside the network (the gateway believes their per-user addresses only from there) and against a
demo: the bidding test places real bids. Reseed afterwards (`deploy/scripts/seed/reset-local.sh`).
