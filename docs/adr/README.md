# Architecture decision records

Short records of significant decisions: the context, what was decided, and what it costs.
New ADRs copy [0000-template.md](0000-template.md) and take the next number.

| # | Decision | Status |
|---|----------|--------|
| [0001](0001-microservices-with-database-per-service.md) | Microservices with a database per service | Accepted |
| [0002](0002-rs256-jwt-with-jwks.md) | RS256 JWTs verified locally through JWKS | Accepted |
| [0003](0003-transactional-outbox.md) | Transactional outbox for every published event | Accepted |
| [0004](0004-sagas-not-two-phase-commit.md) | Sagas instead of two-phase commit | Accepted |
| [0005](0005-dealer-sites-host-based-tenancy.md) | Dealer sites through host-based tenancy in one Next.js app | Accepted |
| [0006](0006-service-discovery.md) | Eureka for service discovery | Accepted |
| [0007](0007-http-interface-clients.md) | RestClient HTTP interfaces instead of OpenFeign | Accepted |
| [0008](0008-no-custom-javascript-on-dealer-sites.md) | No custom JavaScript on dealer sites | Accepted |
| [0009](0009-postgres-for-search.md) | PostgreSQL (FTS + PostGIS + pgvector) for search | Accepted |
| [0010](0010-s3-compatible-object-storage.md) | S3 API for media, RustFS locally | Accepted |
| [0011](0011-search-projection-consistency.md) | Event-time upserts and tombstones keep the search read model correct | Accepted |
| [0012](0012-site-documents-and-publishing.md) | Dealer sites are one validated document with immutable published versions | Accepted |
| [0013](0013-event-carried-store-directory.md) | listing-service keeps its own copy of store membership | Accepted |
| [0014](0014-websocket-hub-with-redis-fan-out.md) | One WebSocket hub, scaled out with Redis pub/sub | Accepted |
| [0015](0015-notification-channels-and-email-queue.md) | Notifications: channels chosen per category, email through a queue | Accepted |
| [0016](0016-ad-slots-and-idempotent-payments.md) | Ad slots: locked wallets in the saga, idempotent payments, signed gateway callbacks | Accepted |
| [0017](0017-auctions-optimistic-bidding.md) | Auctions: optimistic bidding, anti-sniping, one closer, a local copy of listings | Accepted |
| [0018](0018-ai-behind-guards-and-fallbacks.md) | AI behind guards and fallbacks, and only where the sentence supports it | Accepted |
| [0019](0019-hybrid-semantic-search.md) | Semantic search: background embeddings, exact keywords first, fused ranking | Accepted |
| [0020](0020-price-history-from-asking-price-periods.md) | Price history from asking-price periods | Accepted |
| [0021](0021-preorders-places-stages-recorded-deposits.md) | Pre-orders: places under a row lock, a stage per person, recorded deposits | Accepted |
| [0022](0022-signing-in-on-dealer-sites.md) | Signing in on dealer sites through the site's own address | Superseded by 0023 in part |
| [0023](0023-dealer-sites-own-customer-accounts.md) | Each dealer's website has its own customer accounts | Accepted |
| [0024](0024-station-finder-service.md) | Stations in a service of their own, found with PostGIS | Accepted |
| [0025](0025-vehicle-rentals.md) | Vehicle rentals: owners' pages, days that never double-book, payment outside | Accepted |
| [0026](0026-trip-planner.md) | The trip planner: buses with their crew, private trips, one price for the whole trip | Accepted |
| [0027](0027-vehicle-comparison.md) | Comparing two vehicles: facts read live, one stored write-up per pair, a hosted model | Accepted |
| [0028](0028-ask-marketwave-assistant.md) | Ask MarketWave: an assistant that answers through read-only tools | Accepted |
| [0029](0029-trusted-client-address.md) | The visitor's address, worked out once at the gateway | Accepted |
| [0030](0030-production-hardening.md) | Production readiness: what was hardened, and what was measured | Accepted |
