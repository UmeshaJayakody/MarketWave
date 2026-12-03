# Architecture

## Context

```mermaid
flowchart TB
    buyer([Buyer]) & seller([Private seller]) & dealer([Dealer staff]) & admin([Moderator / admin])
    buyer & seller & dealer & admin --> mw[MarketWave]
    visitor([Visitor on a dealer site]) --> mw
    mw --> payhere[PayHere<br/>payments]
    mw --> email[SMTP provider]
    mw --> ai[Embedding / LLM provider]
    mw --> s3[Object storage<br/>vehicle and store media]
    mw --> google[Google OAuth]
```

## Containers

| Container | Tech | Talks to |
|-----------|------|----------|
| Frontend | Next.js 16 (Node) | API gateway (server components + browser) |
| API gateway | Spring Cloud Gateway (WebFlux) | Eureka, Redis (rate limits), every service |
| Config server | Spring Cloud Config | `config-repo/` (native or Git), Kafka (Cloud Bus) |
| Discovery server | Eureka | every service registers and heartbeats |
| Domain services (10) | Spring Boot 4, Spring MVC on virtual threads | own Postgres database, Kafka, Redis where needed |
| Postgres | 16 + PostGIS + pgvector | one database and login per service |
| Kafka | 4.x, KRaft | outbox relays publish, services consume |
| Redis | 7 | rate limits, caches, view counters, WebSocket fan-out |
| Object storage | S3 API (RustFS locally) | browsers upload directly with presigned URLs |

### Request path

1. The browser calls `https://api.<domain>/api/v1/...` (or the frontend's server components call the gateway).
2. The gateway assigns a correlation ID, works out the visitor's address (X-Forwarded-For read only through
   MarketWave's own proxies, passed on as `X-MarketWave-Client`; [ADR 0029](adr/0029-trusted-client-address.md)),
   rejects invalid or expired JWTs, applies the rate limit and routes to `lb://<service>` through Eureka
   (client-side load balancing).
3. The service validates the JWT again against the identity JWKS (defense in depth), authorizes the action next to
   its data, and responds with JSON or an RFC 7807 problem.
4. State changes that others care about write an event to the service's **outbox** in the same transaction. A
   leader-elected relay publishes it to Kafka; consumers apply it idempotently.

### Service internals

Every service follows the same layering, enforced by ArchUnit tests (`LayeredArchitectureRules`):

```
api            controllers, request/response DTOs, mapping to application commands
application    use cases, transactions, authorization checks, calls to ports
domain         entities, value objects, state machines, domain rules (no Spring Web / Kafka)
infrastructure JPA repositories, Kafka consumers/producers, HTTP clients, storage adapters
```

## Key flows

### Posting an ad (choreography saga)

```mermaid
sequenceDiagram
    autonumber
    actor S as Seller
    participant L as listing-service
    participant K as Kafka
    participant C as commerce-service
    participant Q as search-service
    participant N as notification-service

    S->>L: POST /ads/{id}/submit
    L->>L: DRAFT -> SUBMITTED, outbox: ListingSubmitted
    L-->>S: 202 Accepted (status SUBMITTED)
    L--)K: ListingSubmitted (relay)
    K--)C: ListingSubmitted
    C->>C: reserve free or paid slot (idempotent on adId)
    alt slot available
        C--)K: SlotReserved
        K--)L: SlotReserved
        L->>L: SUBMITTED -> PENDING_REVIEW, run moderation chain
        Note over L: auto checks pass + moderator approves
        L->>L: PENDING_REVIEW -> ACTIVE, outbox: ListingPublished
        L--)K: ListingPublished
        K--)Q: index + embed
        K--)N: notify seller, followers, matching wanted-requests
    else no slot
        C--)K: SlotRejected
        K--)L: SlotRejected
        L->>L: SUBMITTED -> PAYMENT_REQUIRED
    end
    Note over L,C: Deleting before approval publishes ListingRemoved,<br/>and commerce releases the slot (compensation).
```

### Buying ad slots (idempotent payment)

```mermaid
sequenceDiagram
    autonumber
    actor U as Seller
    participant C as commerce-service
    participant P as PayHere (or the mock gateway)
    participant L as listing-service
    U->>C: POST /payments {category, pack} + Idempotency-Key
    C->>C: price from the rule in force; payment PENDING (same key returns the same payment)
    C-->>U: checkout form fields + signature
    U->>P: pays on PayHere
    P->>C: POST /payments/payhere/notify (server to server)
    C->>C: verify MD5 signature, store the callback as received, ignore repeats
    C->>C: one transaction: payment SUCCEEDED + credits added + waiting ads served<br/>+ outbox PaymentSucceeded, SlotReserved per ad
    C-->>P: 200
    C--)L: SlotReserved (Kafka): PAYMENT_REQUIRED -> PENDING_REVIEW
    P-->>U: back to /billing/return, which shows the payment's status
```

Slot decisions lock the seller's wallet row for that category, so two submissions cannot both
take the last free slot; repeated or stale requests find the ad's existing reservation
([ADR 0016](adr/0016-ad-slots-and-idempotent-payments.md)). Locally, `PAYMENT_GATEWAY=MOCK`
signs the same way and offers a test page instead of PayHere.

### Live auction

```mermaid
sequenceDiagram
    autonumber
    actor A as Bidder A
    actor B as Bidder B
    participant C as commerce-service
    participant K as Kafka
    participant H as chat-service hub
    participant N as notification-service
    A->>C: POST /auctions/{id}/bids {amount, clientBidId}
    C->>C: check amount >= price + raise; write under version (retry on conflict)
    C->>C: last 2 minutes? end moves to now + 2 minutes
    C-->>A: 201 (same clientBidId again returns the same bid)
    C--)K: BidPlaced (outbox)
    K--)H: BidPlaced
    H-->>B: push on /topic/auctions/{id}: re-read the auction
    K--)N: BidPlaced: "You've been outbid" to the previous leader (email at most every 10 min)
    Note over C: Closer job every 10 s (ShedLock: one instance)<br/>ends due auctions: SOLD, RESERVE_NOT_MET or NO_BIDS -> AuctionEnded
```

Two bids at the same price cannot both win: the second write fails on the row version and is
retried against the new price, where it is too low
([ADR 0017](adr/0017-auctions-optimistic-bidding.md)). Reservations (preorders) follow the same
pattern without the live part: an `Idempotency-Key` on creation, one open reservation per buyer
and ad, a state machine for who may move it where (NEW, CONTACTED, ACCEPTED, REJECTED, CANCELLED),
and a notification to the other side for every move and note.

### Booking a time at a station

```mermaid
sequenceDiagram
    autonumber
    actor V as Customer
    actor O as Station owner
    participant S as station-service
    participant K as Kafka
    participant N as notification-service
    V->>S: GET /stations?lat&lng&radiusKm&openNow (ST_DWithin, approved only)
    V->>S: GET /stations/{id}/slots?date (times from the hours, each with a free bay or not)
    V->>S: POST /stations/{id}/bookings + Idempotency-Key {startsAt, service, phone}
    S-->>V: 201 REQUESTED (the same key again returns the same booking)
    S--)K: BookingRequested (outbox)
    K--)N: "New booking request" to the owner, in the app and by email
    O->>S: POST /stations/{id}/bookings/{bookingId}/accept {message}
    S->>S: lock the station row; accepted at that time < bays?
    S-->>O: 200 ACCEPTED, or SLOT_FULL
    S--)K: BookingAccepted
    K--)N: "Booking confirmed" to the customer, with the owner's message
```

Accepts for one station queue on its row lock, so a time never takes more cars than the station's
bays, however many accepts arrive at once. A new station shows only after an admin approves it;
reviews (one per person) recount the average under the same lock
([ADR 0024](adr/0024-station-finder-service.md)).

### Renting a vehicle

```mermaid
sequenceDiagram
    autonumber
    actor R as Renter
    actor O as Owner
    participant S as rental-service
    participant C as chat-service
    participant K as Kafka
    participant N as notification-service
    R->>S: GET /rentals/vehicles?lat&lng&from&to&driver (approved, free on all those days)
    R->>S: GET /rentals/vehicles/{id}/busy, /quote?from&to&withDriver
    R->>C: POST /chat/conversations {rentalId, body} (owner and title read from rental-service)
    R->>S: POST /rentals/vehicles/{id}/bookings + Idempotency-Key {days, times, driver}
    S-->>R: 201 REQUESTED, with the quoted price kept
    S--)K: RentalRequested (outbox)
    K--)N: "New rental request" to the owner
    O->>S: POST /rentals/bookings/{id}/accept
    S->>S: lock the vehicle row; any accepted booking or block on those days?
    S-->>O: 200 ACCEPTED, or DATES_TAKEN
    S--)K: RentalAccepted
    K--)N: "Rental confirmed" to the renter, with the deposit asked
```

The renter pays the owner, who records the deposit and marks the vehicle returned; the renter
then reviews it, once per booking ([ADR 0025](adr/0025-vehicle-rentals.md)).

### Planning a trip and booking a bus

```mermaid
sequenceDiagram
    autonumber
    actor T as Traveller
    actor O as Operator
    participant S as rental-service
    participant K as Kafka
    participant N as notification-service
    T->>S: POST /rentals/trips {group, days, pickup, stops by day} (private; distance worked out)
    T->>S: GET /rentals/trip-buses?from&to&seats&lat&lng (approved, no confirmed trip on those days)
    T->>S: POST /rentals/trips/{id}/requests?busId + Idempotency-Key
    S--)K: TripRequested (outbox, keyed by bus)
    K--)N: "Trip request" to the operator
    O->>S: GET /rentals/trip-requests/{id} (the whole schedule), POST .../quote {amount}
    S--)K: TripQuoted
    K--)N: "Bus quoted Rs ..." to the traveller
    T->>S: POST /rentals/trip-requests/{id}/confirm
    S->>S: lock the trip row, then the bus row; bus confirmed on any of those days?
    S-->>T: 200 CONFIRMED (the trip's other requests withdrawn), or DATES_TAKEN
    S--)K: TripConfirmed, TripWithdrawn for the others
```

Travellers and operators message each other about a bus (chat subject TRIP); after the trip the
operator marks it done and the traveller reviews the bus and its crew
([ADR 0026](adr/0026-trip-planner.md)).

### Serving and publishing a dealer site

```mermaid
sequenceDiagram
    autonumber
    actor V as Visitor
    participant F as Next.js (proxy.ts)
    participant G as API gateway
    participant S as site-service
    participant Q as search-service
    participant R as Redis
    V->>F: GET toyotalanka.marketwave.lk/stock
    F->>F: tenant from Host, rewrite to /sites/toyotalanka/stock
    F->>F: cached? (use cache, tag site:toyotalanka)
    F->>G: GET /api/v1/sites/toyotalanka (cache miss)
    G->>S: route
    S->>R: cache-aside (jittered TTL, single flight per replica)
    S-->>F: store profile + published document (theme, pages, blocks)
    F->>G: GET /api/v1/search/ads?storeId=... (inventory blocks, cached 60 s)
    G->>Q: route
    F-->>V: HTML rendered from the block registry, links kept on the dealer's host
```

```mermaid
sequenceDiagram
    autonumber
    actor D as Dealer (editor)
    participant S as site-service
    participant DB as site_db
    participant R as Redis
    participant F as Next.js /api/revalidate
    D->>S: PUT /stores/{id}/site, If-Match: "7" (autosave)
    S->>S: validate document against the block registry
    S->>DB: save draft (version 7 -> 8), or 409 if someone saved first
    D->>S: POST /stores/{id}/site/publish
    S->>DB: one transaction: immutable site_versions row + published pointer + outbox SitePublished
    S->>R: after commit: evict site:toyotalanka
    S-)F: after commit, async: tags [site:toyotalanka] + shared secret
    F->>F: revalidateTag: the next visitor gets the new version
```

Rollback publishes an old version again as a new one, so history only grows
([ADR 0012](adr/0012-site-documents-and-publishing.md)). Dealer staff post ads for their store; listing-service checks
them against its own copy of store membership, kept current from site events
([ADR 0013](adr/0013-event-carried-store-directory.md)).

### Chat and notifications

```mermaid
sequenceDiagram
    autonumber
    actor B as Buyer
    participant G as API gateway
    participant C as chat-service (any instance)
    participant R as Redis pub/sub
    participant H as hub instance holding the seller's socket
    participant N as notification-service
    actor S as Seller
    S->>G: WebSocket /ws, STOMP CONNECT with Bearer token
    G->>H: forwarded; token checked, subscribed to /user/queue/events
    B->>G: POST /chat/conversations/{id}/messages (clientMessageId)
    G->>C: route
    C->>C: one transaction: lock row, seq 7, unread +1, outbox MessageSent (seller connected?)
    C->>R: after commit: deliveries for seller and buyer
    R->>H: every instance receives it
    H-->>S: {"type":"message", ...} on the seller's socket
    C-->>B: 201 message (a retry with the same clientMessageId returns it again)
    C-)N: MessageSent via Kafka: email only if the seller was away (throttled)
    Note over N,H: Ad approved -> notification stored + NotificationCreated -><br/>hub pushes {"type":"notification"} to the seller's bell
```

Messages travel over HTTP and pushes over the socket; after a reconnect the browser reloads from the
API, so a push lost in pub/sub costs nothing ([ADR 0014](adr/0014-websocket-hub-with-redis-fan-out.md)).
notification-service queues emails in its database and sends them from one leader-elected job, with
saved-search alerts batched into digests ([ADR 0015](adr/0015-notification-channels-and-email-queue.md)).

### Search and saved-search alerts (CQRS)

```mermaid
sequenceDiagram
    autonumber
    participant L as listing-service
    participant K as Kafka (listing events)
    participant S as search-service
    participant DB as search_db (PostGIS)
    actor B as Buyer
    L->>K: ListingPublished (full snapshot, via outbox)
    K->>S: deliver (at least once, keyed by ad)
    S->>DB: one transaction: inbox row + upsert if newer (event time) + match saved searches
    S->>K: SavedSearchMatched per new match (outbox) for notification-service
    B->>S: GET /api/v1/search/ads?q=aqua&near=kandy&radiusKm=25
    S->>DB: full-text (GIN) + filters + ST_DWithin (GiST), keyset paging
    Note over S,DB: No exact match: retry by trigram similarity (typos).<br/>Facet counts and suggestions: Redis cache-aside with jittered TTLs.
    S-->>B: results, cursor, match EXACT | FUZZY
```

The read model is eventually consistent and rebuildable by replaying the listing topic; event-time conditional
upserts and tombstones keep it correct under redelivery ([ADR 0011](adr/0011-search-projection-consistency.md)).

### Typed sentences and semantic search

```mermaid
sequenceDiagram
    autonumber
    actor B as Buyer
    participant S as search-service
    participant G as AiGuard
    participant M as Chat / embedding model
    participant DB as search_db (pgvector)
    B->>S: GET /search/understand?q=family SUV under 8 million near Kandy
    S->>S: rules: body=suv, priceMax=8000000, near=kandy, keyword "family"
    S->>G: read the sentence (circuit breaker, bulkhead, timeout)
    G->>M: structured output
    M-->>S: fields, checked against the vocabulary and the sentence (grounding)
    S-->>B: filters + queryString (cached by sentence)
    B->>S: GET /search/ads?body=suv&priceMax=...&q=family&smart=1
    S->>G: embed "family" (cached an hour)
    S->>DB: best 100 full-text + nearest 100 vectors (closer than 0.45), same filters
    DB-->>S: fused by reciprocal rank
    S-->>B: results, match SEMANTIC
    Note over S,DB: A leader-elected job embeds new and edited ads in batches,<br/>outside the projection's transaction. No model: keywords and rules only.
```

Plain keyword searches stay exact and use meaning only when nothing matches the words or their spelling
([ADR 0019](adr/0019-hybrid-semantic-search.md)). Every model call is guarded and has a fallback, and what a model
says is used only where the sentence supports it ([ADR 0018](adr/0018-ai-behind-guards-and-fallbacks.md)).

### Comparing two vehicles

```mermaid
sequenceDiagram
    autonumber
    actor B as Buyer
    participant F as Next.js
    participant S as search-service
    participant DB as search_db
    participant G as AiGuard
    participant M as Chat model
    B->>F: /compare/{left}-vs-{right} (from the compare tray)
    F->>S: GET /api/v1/compare/{left}/{right}
    S->>DB: both ads (sold ones too), price checks, the stored write-up
    S-->>F: facts, differences worked out in code, write-up READY / NONE / STALE / GENERATING
    F-->>B: the page, facts first
    B->>S: POST .../write-up (when none is stored; 10 new pairs an hour per visitor)
    S->>DB: INSERT ... ON CONFLICT DO UPDATE ... WHERE replaceable (the row is the lock)
    S-->>B: GENERATING
    S->>G: in the background: the brief, from each vehicle's side ("search.compare", 2 min)
    G->>M: structured output
    M-->>S: summary, pros and cons, verdict
    S->>S: numbers must be in the brief; pros and cons that contradict a difference dropped
    S->>DB: READY for 30 days (or FAILED)
    B->>S: GET every few seconds until it's written
```

Each pair is written once a month, or sooner when either ad changes (event times compared on read), however many
people open it ([ADR 0027](adr/0027-vehicle-comparison.md)).

### Asking MarketWave

```mermaid
sequenceDiagram
    autonumber
    actor V as Visitor
    participant A as assistant-service
    participant R as Redis
    participant K as assistant_db (pgvector)
    participant M as Chat model (AiGuard)
    participant S as search, listing, site, station, rental, commerce
    V->>A: POST /api/v1/assistant/messages {question, conversationId?} (token if signed in)
    A->>R: today's questions for this account or address (20 / 100), and the site's token budget
    A-->>V: 429 TOO_MANY_QUESTIONS, before anything streams
    A->>K: the chat's last 12 messages; the two help passages closest to the question
    A->>M: instructions + passages + history + question, with the tools (account tools only when signed in)
    M->>A: call searchVehicles {category: vans, fuel: DIESEL, maxPrice, town: Kandy}
    A->>S: GET /api/v1/search/ads?category=vans&fuel=DIESEL&priceMax=...&near=kandy
    A-->>V: event: card {kind: vehicles, items: [...]} (the real data)
    M-->>A: the answer, token by token
    A-->>V: event: text ... then event: done {offline, remainingToday}
    A->>K: the question and the answer with its cards, tools and tokens
```

Tools only read, through the other services' APIs; a signed-in visitor's own things are read with their token, so
each service decides what is theirs. Without a model (or when it fails or says nothing) the answer is the vehicles
matching the words and the closest help. Help and guides are kept up to date from site-service's events
([ADR 0028](adr/0028-ask-marketwave-assistant.md)).

### Wanted requests and price estimates

Wanted requests are matched like saved searches: when an ad goes live, one statement matches it against every open
request (criteria in columns) and records each match once; sellers can also offer a live ad, and either way
`WantedMatched` tells the buyer. Price estimates come from comparable live ads in the read model (same model within a
year, widening until there are enough; adjusted for age and mileage; median and middle half).

```mermaid
sequenceDiagram
    autonumber
    actor O as Owner
    participant L as listing-service
    participant E as Eureka + LoadBalancer
    participant S as search-service
    O->>L: GET /api/v1/garage
    L->>L: read the owner's vehicles (no transaction held while calling out)
    par one virtual thread per vehicle
        L->>E: http://search-service (circuit breaker "search", 2 s)
        E->>S: GET /api/v1/insights/price?brand=toyota&model=aqua&year=2018&mileageKm=48000
        S-->>L: estimate, range, basis, confidence (or 204: too few comparables)
    end
    L-->>O: vehicles, each AVAILABLE, NOT_ENOUGH_DATA or UNAVAILABLE
    Note over L,S: search-service down: the breaker opens, the garage still loads<br/>and says estimates are unavailable.
```

## Cross-cutting concerns

| Concern | Where |
|---------|-------|
| Errors | `commons-web` `ProblemDetailsExceptionHandler`: RFC 7807 with `code`, `traceId`, `correlationId` |
| AuthN/AuthZ | `commons-security`: resource server per service, `@PreAuthorize` + ownership checks in use cases |
| Events | `commons-events`: outbox publisher (`Propagation.MANDATORY`), relay (ShedLock), inbox (`processed_events`), DLT |
| Config | `config-repo/` via config-server; `@RefreshScope` + Cloud Bus for live changes |
| Resilience | gateway circuit breakers, retries and rate limits; Resilience4j on synchronous service calls |
| AI | `commons-ai`: models chosen by configuration, every call through `AiGuard` (circuit breaker, bulkhead, timeout), a non-AI fallback for each feature |
| Observability | traces (Zipkin) across HTTP and Kafka, metrics (Prometheus via Eureka discovery), ECS JSON logs to ELK |
