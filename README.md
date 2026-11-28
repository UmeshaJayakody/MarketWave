# MarketWave

A multi-country online vehicle marketplace where private sellers and dealers publish vehicle ads, buyers find them
through filters, maps and natural-language search, and **every dealer gets their own branded website** built with a
drag-and-drop page builder.

Built as a set of Spring Boot microservices behind an API gateway, with event-driven communication over Kafka and a
Next.js frontend that serves both the marketplace and all dealer sites.

---

## Highlights

- **Dealer websites**: `toyotalanka.marketwave.lk` (or `marketwave.lk/s/toyotalanka`) is a full site with the dealer's
  theme, pages and live stock. Dealers design it with a block-based editor that has undo/redo, draft/publish and
  version history. Each site has its own customer accounts, apart from MarketWave's: visitors sign up there, then
  pre-order, message the dealer, save vehicles and get notifications without leaving it, and the dealer words the
  sign-in pages and switches each feature on or off in the editor.
- **Search**: filters, map and radius search (PostGIS), full-text search, and AI semantic search (pgvector + Spring AI)
  that understands queries like *"family SUV under 8 million near Kandy"*.
- **Realtime**: buyer-seller chat, live auction bids and notification badges over WebSockets (STOMP + Redis pub/sub).
- **Commerce**: free ads every month, paid ad slots through PayHere, live auctions with anti-sniping, and pre-orders:
  a dealer lists a vehicle on its way, buyers register for its places (on MarketWave, or as the dealer's own
  customers on the dealer's site), and the dealer moves each buyer through the shipment stages.
- **Station finder**: two finders, EV charging (by connector, with a guide to each plug) and service and wash, for
  stations near you (PostGIS radius search), filtered by open now and offers, with live numbers on each page and the
  home page. Each station shows its services and prices, chargers, hours and reviews, and takes bookings: the owner
  accepts or declines, and a time never takes more cars than the station has bays.
- **Rentals**: owners and rental businesses rent out cars, vans and buses, with or without their driver. Renters find
  vehicles free on their days near them, see the price worked out from the rates, ask, and message the owner; an
  accepted day is never given to two renters.
- **Trip planner**: groups plan a trip day by day (pickup, stops, nights away) and ask buses that come with their own
  driver and conductor, whose experience, licence and safety record show on the bus's page. Each operator sends one
  price for the whole trip; confirming one books the bus for those days and withdraws the others.
- **Production patterns**: transactional outbox, sagas, idempotent consumers and POSTs, circuit breakers, rate
  limiting, leader-elected schedulers, distributed tracing, centralized logs.

## Architecture

```mermaid
flowchart LR
    browser([Browser<br/>marketplace + dealer sites])
    browser --> fe[Next.js frontend<br/>host-based tenant routing]
    browser --> gw
    fe --> gw[API Gateway<br/>JWT check, rate limit,<br/>circuit breakers]

    gw --> identity[identity-service]
    gw --> listing[listing-service]
    gw --> search[search-service]
    gw --> site[site-service]
    gw --> chat[chat-service<br/>WebSocket hub]
    gw --> commerce[commerce-service]
    gw --> notification[notification-service]
    gw --> station[station-service]
    gw --> rental[rental-service]
    gw --> assistant[assistant-service<br/>Ask MarketWave]

    subgraph platform[Platform]
        config[Config Server]
        eureka[Eureka]
    end

    listing & site & commerce & identity & chat & station & rental -- outbox --> kafka[(Kafka)]
    kafka --> search & notification & commerce & listing & chat & assistant
    assistant -. read-only tools .-> search & listing & site & station & rental & commerce

    identity --- db1[(identity_db)]
    listing --- db2[(listing_db)]
    search --- db3[(search_db<br/>PostGIS + pgvector)]
    site --- db4[(site_db)]
    commerce --- db5[(commerce_db)]
    station --- db6[(station_db<br/>PostGIS)]
    rental --- db7[(rental_db<br/>PostGIS)]
    assistant --- db8[(assistant_db<br/>pgvector)]
```

| Service | Responsibility |
|---------|----------------|
| `api-gateway` | Single entry point: routing via Eureka, edge JWT validation, Redis rate limits, retries, circuit breakers, CORS, aggregated Swagger UI |
| `identity-service` | Accounts, RS256 JWTs + JWKS, refresh-token rotation, email verification, Google login, roles |
| `listing-service` | Vehicle ads and their lifecycle, taxonomy, media uploads, likes, moderation, My Garage |
| `search-service` | CQRS read model: filters, geo and full-text search, semantic search, saved searches, wanted-request matching, price insights |
| `site-service` | Dealer stores and staff, site documents (theme + pages + blocks), published versions, store blogs |
| `chat-service` | Conversations and messages; the WebSocket hub for chat, live bids and notification badges |
| `commerce-service` | Pricing rules, ad slots in the posting saga, PayHere payments, pre-orders, live auctions |
| `notification-service` | In-app notifications, per-category preferences, and activity emails (instant and digests) |
| `station-service` | Service, wash and EV charging stations: approval, radius search, bookings against bays, offers, reviews |
| `rental-service` | Vehicle rentals (owners' profiles, vehicles approved once, search by place and free days, requests with or without a driver, reviews) and the trip planner (buses with their crew, private trips, quotes, confirmations) |
| `assistant-service` | Ask MarketWave: answers that stream, through read-only tools over the other services' APIs (and a signed-in visitor's own things with their token), MarketWave's help and guides found by words and meaning, chats, daily limits and a token budget |
| `config-server`, `discovery-server` | Centralized configuration (Spring Cloud Config + Bus) and service registry (Eureka) |

Each service owns its own database; services share data only through APIs and events.
See [docs/architecture.md](docs/architecture.md) for flows and [docs/adr](docs/adr) for the decisions behind them.

## Tech stack

| Layer | Technology |
|-------|-----------|
| Backend | Java 21, Spring Boot 4, Spring Cloud 2025.1 (Gateway, Config, Bus, Eureka, LoadBalancer), Resilience4j |
| Data | PostgreSQL 16 + PostGIS + pgvector, Flyway, Redis |
| Messaging | Apache Kafka 4 (KRaft), transactional outbox |
| AI | Spring AI (embeddings + query understanding) |
| Frontend | Next.js 16, React 19, TypeScript, Tailwind CSS 4, Radix UI, TanStack Query |
| Observability | Micrometer, Zipkin, Prometheus, Grafana, ELK |
| Testing | JUnit 5, Mockito, Testcontainers, ArchUnit, Vitest, Playwright |
| Delivery | Docker, GitHub Actions, GHCR |

## Run it locally

Prerequisites: Docker Desktop, JDK 21+, Node.js 22+.

```bash
# 1. Infrastructure: Postgres, Redis, Kafka, object storage, Mailpit, Zipkin
cd deploy/compose && docker compose up -d

# 2a. Everything in containers
docker compose --profile apps up -d --build

# 2b. ...or run the backend from local jars (faster while developing)
cd backend && ./mvnw install -DskipTests && cd ..
deploy/scripts/run-local.sh start        # config, discovery, gateway + every built service
deploy/scripts/smoke-identity.sh         # register, token, refresh, email: end to end through the gateway
deploy/scripts/smoke-listing.sh          # post an ad with a photo, approve it, then find it on its page and in search
cd frontend && npm install && npm run dev   # or npm run preview: the production build, at its real speed
```

The first start creates an administrator from `BOOTSTRAP_ADMIN_EMAIL` / `BOOTSTRAP_ADMIN_PASSWORD`
(defaults in [.env.example](.env.example)); verification and password-reset emails land in Mailpit. Payments use a
mock gateway with a test page (`PAYMENT_GATEWAY=MOCK`); set `PAYHERE` and the merchant id and secret for the PayHere
sandbox.

**Email.** Every email (account emails from identity-service, activity emails from notification-service) uses one
layout from `backend/platform/commons-mail`: the logo, a photo for its topic or the vehicle's own, one button, and a
footer naming MarketWave and Motionstack; a dealer website's customers get it in the dealer's name, logo and colour.
Locally everything lands in Mailpit (http://localhost:8025), which the seed and the end-to-end tests read. To send
real email through Gmail, put the account in `deploy/.env.mail` (git-ignored; `MAIL_HOST=smtp.gmail.com`,
`MAIL_PORT=587`, `MAIL_USERNAME`, an app password in `MAIL_PASSWORD`, `MAIL_SMTP_AUTH=true`, `MAIL_STARTTLS=true`,
`MAIL_FROM`) and start the services with `MAIL_PROVIDER=gmail deploy/scripts/run-local.sh start`. The email previews
test in each service writes every email as a web page to `target/mail-previews`; with `MAIL_PREVIEW_TO` set (and the
same settings) notification-service's also sends them to that inbox.

AI is optional: without a model, search reads sentences with rules and ranks by keywords, the listing assistant
uses templates, and Ask MarketWave answers with the vehicles matching the words and the closest help. To try the AI path locally, `docker compose --profile ai up -d` starts Ollama and pulls
nomic-embed-text and qwen2.5:1.5b (about 1.3 GB); then start the services with `AI_CHAT_PROVIDER=ollama
AI_EMBEDDING_PROVIDER=ollama AI_TIMEOUT=10s` (a CPU-only model needs the longer timeout). A small CPU model is slow
(about 20 seconds for a comparison) and makes mistakes, so for anything more than trying it use a hosted model: copy
`deploy/.env.ai.example` to `deploy/.env.ai` (git-ignored) and put a token in. The example uses GitHub Models
(`SPRING_AI_OPENAI_BASE_URL=https://models.github.ai/inference`, a fine-grained token with "Models: read",
`OPENAI_CHAT_MODEL=openai/gpt-4.1-mini`), which is free with daily limits and fine for development; production uses
a paid OpenAI-compatible API the same way. `run-local.sh` and `reset-local.sh` read the file, and a setting given on
the command line still wins. Search's vectors stay on the local embedding model.

| URL | What |
|-----|------|
| http://localhost:3000 | Marketplace |
| http://localhost:3000/dealers/join | Open a store and get a website (seller account with a confirmed email) |
| http://localhost:3000/messages | Conversations with buyers and sellers (open two browsers to see them live) |
| http://localhost:3000/seller/billing | Free ads left this month, ad slots, and payments |
| http://localhost:3000/auctions | Auctions running now (start one from My ads on a live ad) |
| http://localhost:3000/wanted | Wanted requests: what buyers are looking for; post one, or offer a vehicle |
| http://localhost:3000/compare | Compare two vehicles: press Compare on two ads, then open the tray; popular comparisons |
| Ask MarketWave (the sparkles in the header) | The assistant: vehicles, prices, dealers, stations, rentals, trips and how MarketWave works; signed in, your own pre-orders, ads and bookings |
| http://localhost:3000/account/garage | My Garage: what your vehicles would sell for |
| http://toyotalanka.localhost:3000 | A dealer site (any handle; `*.localhost` needs no DNS setup) |
| http://localhost:8080/swagger-ui.html | API docs for all services |
| http://localhost:8761 | Eureka dashboard |
| http://localhost:9411 | Zipkin traces |
| http://localhost:8025 | Mailpit (all outgoing email) |
| http://localhost:3001 | Grafana (`--profile observability`) |
| http://localhost:5601 | Kibana (`--profile logging`) |

Tests: `cd backend && ./mvnw verify` (unit), `./mvnw verify -Pit` (+ Testcontainers integration tests),
`cd frontend && npm test && npm run e2e`. With the backend running, the e2e suite also walks the main journeys in a
browser: a new seller posts an ad with a photo, a moderator approves it, a buyer finds and saves it; a dealer opens a
store, builds the website in the editor, publishes it and visits it on its own subdomain; a buyer and a seller chat
live in two browsers, and the seller's bell and inbox hear about the approved ad; a seller out of free ads buys a
slot through the mock gateway and the waiting ad goes to review; two bidders outbid each other live; buyers fill a
dealer's pre-order and the dealer moves one of them through the shipment stages; a visitor signs up on a dealer's own
site, confirms their email there, pre-orders, saves and messages without leaving it, and the dealer answers from
MarketWave; a dealer words the sign-in page in the editor and switches accounts off; a buyer posts a wanted request from a
sentence, a new ad is matched to it and a seller offers another; an owner values their car in My Garage. It also opens every
page, signed out, signed in and as an admin, on desktop and phone sizes: each loads without console errors,
nothing scrolls sideways, and each has exactly one main heading.

## Repository layout

```
backend/
  platform/   shared libraries: commons-core, -web, -security, -events, -observability, -test
  infra/      config-server, discovery-server, api-gateway
  services/   identity, listing, search, site, chat, commerce, notification
frontend/     Next.js app (marketplace + dealer sites)
config-repo/  centralized configuration served by config-server
deploy/       docker compose, Postgres image, observability configs
docs/         architecture, ADRs, data model
```

## Documentation

- [Architecture and key flows](docs/architecture.md)
- [Data model per service](docs/data-model.md)
- [Architecture decision records](docs/adr)

## Roadmap

- [x] Phase 0: Foundations (platform libraries, gateway, config, discovery, compose stack, CI, frontend shell)
- [x] Phase 1: Identity (accounts, JWT + JWKS, refresh rotation, email verification, Google login, account UI)
- [x] Phase 2: Listings (ad wizard, media uploads, lifecycle, moderation, likes)
- [x] Phase 3: Search and discovery (read model, filters, geo, full-text, saved searches)
- [x] Phase 4: Dealer stores and websites (page builder, publish/versions, subdomain routing)
- [x] Phase 5: Chat and notifications (WebSocket hub, read receipts, typing, notification feed, preferences, email digests)
- [x] Phase 6: Commerce (pricing rules, ad slots, PayHere payments, reservations, live auctions)
- [x] Phase 7: AI and insights (sentences read as filters, semantic search, wanted requests, My Garage price
  estimates, description drafts, AI scam check)
- [x] Phase 8: Pre-orders (dealers' vehicles on their way: places, each buyer's shipment stages, messages to everyone,
  recorded deposits)
- [x] Phase 9: Station finder (service, wash and EV charging stations on a map: approval, chargers, hours, offers,
  bookings and reviews)
- [x] Phase 10: Vehicle rentals (owners' pages, vehicles with or without a driver, free days, requests, deposits, reviews)
- [x] Phase 11: Trip planner (buses with their driver and conductor, trips planned day by day, one price for the whole trip)
- [x] Phase 12: AI-powered vehicle comparison (two listed vehicles side by side, with an AI write-up of which is the better buy)
- [x] Phase 13: Ask MarketWave, the assistant (answers through read-only tools, help and guides, chats, limits)
- [x] Phase 14: Production readiness (connection pools, the gateway's actuator, security headers, production secrets, dashboard and alerts, load tests; see the [runbook](docs/runbook.md))
- [ ] Phase 15: Deployment
