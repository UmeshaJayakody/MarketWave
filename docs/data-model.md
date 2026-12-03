# Data model

Each service owns a separate PostgreSQL database (`<service>_db`) and login. There are **no foreign keys between
services**: a listing stores `owner_id` and `store_id` as plain UUIDs, and the owning services publish events when
those records change. Flyway migrations in each service (`src/main/resources/db/migration`) are the source of truth;
this page is the map.

Conventions: UUIDv7 primary keys generated in the application (time-ordered, index-friendly), `TIMESTAMPTZ`
everywhere (the platform is multi-country), `version` columns for optimistic locking on contended rows, soft delete
(`deleted_at`) where history matters. Every event-publishing service also has `outbox_events`, `processed_events` and
`shedlock` (from `commons-events`).

## identity_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `users` | account | `email CITEXT UNIQUE`, `password_hash` (bcrypt, null for Google-only accounts), `status`, `email_verified_at`, profile fields, `country`, `city` |
| `user_roles` | roles per user | BUYER, SELLER, MODERATOR, ADMIN (a user can hold several; the README had one `role` column) |
| `user_settings` | preferences | language, currency, theme, notification channels |
| `refresh_tokens` | sessions | stores a **hash** of the token, `family_id` for rotation and reuse detection, `expires_at`, `revoked_at`, user agent |
| `one_time_tokens` | email verification, password reset | hashed, single use, short expiry |
| `oauth_identities` | Google sign-in links | `(provider, subject)` unique |

## listing_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `vehicle_brands`, `vehicle_models`, `body_types`, `ad_categories` | taxonomy | read-mostly, cached (Hibernate 2nd-level cache) |
| `vehicle_ads` | the ad | `slug`, `status` (state machine), `version`, specs, `price` + `currency`, `country`/`city`/lat/lng, `features JSONB`, `published_at`, `expires_at`, denormalized `like_count` and `view_count` |
| `vehicle_media` | photos/videos | `object_key`, `view` (front/back/interior...), `sort_order`, `status` (PENDING_UPLOAD, READY), thumbnail keys |
| `ad_likes` | saved ads | `(user_id, ad_id)` unique |
| `garage_vehicles` | My Garage | vehicles people own (make, model, year, mileage, fuel...), valued on request by search-service's price insights; not ads |
| `reports` | abuse reports | reporter, reason, status |
| `moderation_decisions` | audit trail | who approved or rejected what, and why |

`stores` and `store_members` in listing_db are a local copy of site_db's, kept current from site events, so posting
an ad for a store and showing the dealer on the ad page never call site-service
([ADR 0013](adr/0013-event-carried-store-directory.md)).

Views are counted in Redis (`INCR`, and HyperLogLog for unique viewers) and flushed to `view_count` by a scheduled job,
so a popular ad does not turn every page view into a row lock.

## search_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `ad_documents` | CQRS read model of ads that have been live | denormalized taxonomy (ids, slugs, names), `search_vector TSVECTOR` (weighted: title/make/model A, city/category B, description C; GIN), `location GEOGRAPHY(Point)` (GiST, from the ad or its city centre), `live` + `source_event_at` for event-time upserts and tombstones ([ADR 0011](adr/0011-search-projection-consistency.md)); trigram indexes for suggestions and typo fallback; `embedding vector(N)` (HNSW, cosine) with the `embedding_input` it was made from and the `embedding_model` that made it ([ADR 0019](adr/0019-hybrid-semantic-search.md)); all partial on `live` |
| `cities` | gazetteer | city centres for "within 25 km of Kandy" and for ads without coordinates |
| `saved_searches` | saved searches and alerts | criteria in columns (slugs, ranges, point + radius), not JSON, so one SQL statement matches a new ad against all of them (reverse search) |
| `saved_search_matches` | alert dedupe | `(saved_search_id, ad_id)` primary key: one alert per ad per search |
| `wanted_requests` | what buyers are looking for | criteria in columns like saved searches, a title and description, `buyer_name` ("Nimal P."), OPEN or CLOSED, open 60 days |
| `wanted_matches` | ads matched to a request | `(request_id, ad_id)` primary key; `source` AUTO (found when listed) or OFFERED (by its seller, with a message) |
| `price_observations` | price history | one row per price an ad was live at: spec columns (country, make, model, year, fuel, gearbox), `price`, `currency`, `live_from`, `live_to` (null while open; one open row per ad); kept after the ad is gone; monthly averages and middle halves per spec are built from it ([ADR 0020](adr/0020-price-history-from-asking-price-periods.md)) |
| `ad_comparisons` | AI write-ups of two vehicles | one row per pair (`ad_a`, `ad_b`: the IDs ordered as strings); `status` GENERATING, READY, FAILED or STALE; `content` JSONB, `model`, `prompt_version`; the ads' event times when written (`a_event_at`, `b_event_at`) to tell when it's stale; `started_at` (the claim), `written_at`, `expires_at` (30 days on); `views`, `reports`; the row is the lock for writing it ([ADR 0027](adr/0027-vehicle-comparison.md)) |
| `ad_comparison_reports` | reports of a write-up | `(ad_a, ad_b, reporter_id)` primary key: one report per person; removed with the comparison |

Changes from the original design: PostGIS `geography` + GiST instead of a B-tree on `(latitude, longitude)` (radius
queries need a spatial index); **HNSW** instead of IVFFlat (IVFFlat must be built after data exists, and the README
created it on an empty table); embedding dimension comes from configuration because it depends on the model (a Flyway
placeholder sets the column size).

## site_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `stores` | dealer business profile | `handle` (the subdomain; `CITEXT`, unique, never reused), name, tagline, contact, address, lat/lng, `opening_hours JSONB`, social links, `status` ACTIVE / SUSPENDED, `version`; trigram index on name for the directory |
| `store_members` | dealer staff | `(store_id, user_id)` with OWNER (everything) / MANAGER (profile, site, publishing, ads) / EDITOR (draft and blog) |
| `sites` | one website per store | `draft JSONB` (what the editor autosaves), `published_version_id`, `version` (optimistic lock, sent as the ETag) |
| `site_versions` | published history | immutable JSONB document, `number` unique per site, note, who and when; rollback publishes an old document as a new version |
| `blog_posts` | store blog | `slug` unique per store, Markdown-subset body (rendered without HTML), DRAFT / PUBLISHED |

The site document (theme, pages, blocks, footer) is validated against the block registry on every save
([ADR 0012](adr/0012-site-documents-and-publishing.md)). This replaces `store_page_configs` (one mutable row) with a
draft plus immutable versions, which makes publish, history and rollback possible. `custom_js` is dropped: arbitrary
dealer JavaScript on the shared origin would be stored XSS ([ADR 0008](adr/0008-no-custom-javascript-on-dealer-sites.md)).
Custom domains (`site_domains`, with verification token and status) and a media library come with the premium plan.

## chat_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `conversations` | one person asking about one ad, rental vehicle or trip bus | `subject_type` AD, RENTAL or TRIP (`ad_id` holds the ad's, vehicle's or bus's ID); unique `(subject_type, ad_id, buyer_id)`; the ad or vehicle as it was when they asked (title, slug, image, price); both names (the store's for a dealer's ad); `last_seq`; per side `*_read_seq` and `*_unread`; inbox indexes on `(buyer_id, last_message_at, id)` and `(seller_id, ...)` |
| `messages` | messages | `seq` numbered per conversation under a row lock (unique with the conversation); `client_message_id` unique per sender, so a retried send returns the original |

Read receipts and badges are counters on the conversation row, kept with the messages in one
transaction, so an inbox is one indexed query and the header badge one count
([ADR 0014](adr/0014-websocket-hub-with-redis-fan-out.md)). Presence lives in Redis, not here.

## commerce_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `pricing_rules` | free ads per month and slot price | per country and category (null = the country's default), effective from the first of a month; unique `(country, category_id, effective_from)` with `NULLS NOT DISTINCT` |
| `slot_wallets` | bought slots left | `(user_id, category_id)` with `credits >= 0`; locked `FOR UPDATE` while a slot is decided (replaces `user_ad_quota`) |
| `credit_ledger` | every change to credits | PURCHASE, RESERVED, RELEASED with the payment or ad |
| `slot_reservations` | the slot behind each submission | RESERVED, CONSUMED, RELEASED, or REJECTED (waiting for payment); source FREE or CREDIT, the month a free slot counts against; at most one open per ad (partial unique index) |
| `payments` | slot purchases | unique `(user_id, idempotency_key)` + `request_hash`, gateway and its reference, status PENDING, SUCCEEDED, FAILED, CANCELLED |
| `payment_webhook_events` | gateway callbacks as received | payload JSONB, whether the signature was valid, and what we made of it |
| `listings` | copy of ads from listing events | owner, title, slug, price, image, `live`, `source_event_at` (event-time upserts) |
| `auctions`, `bids` | live auctions | `version` for optimistic locking, `current_price`, leader, `bid_count`, `ends_at` (moved by late bids), outcome; one open auction per ad; bids unique per `(bidder_id, client_bid_id)` |
| `preorder_settings` | which ads take reservations | `enabled` and a note for buyers, per ad |
| `preorders`, `preorder_messages` | reservations and their notes | status NEW, CONTACTED, ACCEPTED, REJECTED, CANCELLED; unique `(buyer_id, idempotency_key)`; one open reservation per buyer and ad (partial unique index) |

## rental_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `rental_hosts` | owners' public profiles | one per account (`user_id` unique), business or person, contact, pin, rating over all their vehicles |
| `rental_vehicles` | vehicles for rent | kind, make, model, year, seats, gearbox, fuel; daily and weekly rates, km included and extra-km rate, deposit; driver SELF_DRIVE, WITH_DRIVER or EITHER with the driver's daily rate; minimum and maximum days; status PENDING, APPROVED, REJECTED, SUSPENDED or PAUSED; generated `geography(Point)` with a GiST index on approved ones |
| `rental_vehicle_features`, `rental_vehicle_photos` | what it has, its photos | ordered |
| `rental_blocks` | days the owner keeps it back | both days included |
| `rental_bookings` | requests | days (`DATE`), pickup and return as minutes after midnight, driver or not, the quoted price kept; REQUESTED, ACCEPTED, DECLINED, CANCELLED, COMPLETED; the deposit the owner recorded; unique `(renter_id, idempotency_key)` |
| `rental_reviews`, `rental_review_reports` | ratings and reports | one review per booking, the owner's reply, `hidden`; one report per reporter |

Accepting a booking locks the vehicle row and refuses days overlapping an accepted booking or a
block; reviews recount the vehicle's rating, then the owner's, under row locks
([ADR 0025](adr/0025-vehicle-rentals.md)).

The trip planner's tables are in `rental_db` too:

| Table | Purpose | Notes |
|-------|---------|-------|
| `trip_crew` | an operator's drivers and conductors | role DRIVER or CONDUCTOR, years of experience, years on buses, licence class and accident-free years (drivers), first aid, languages, regions they know |
| `trip_buses` | buses for trips | seats (10 to 80) and layout (2x1, 2x2, 2x3), insurance, route permit, last service, per-km rate, minimum km a day, crew allowance a day, `driver_id` and `conductor_id`; statuses as for rental vehicles; generated `geography(Point)` with a GiST index on approved ones |
| `trip_bus_amenities`, `trip_bus_photos` | what's on board, its photos | photos ordered |
| `trips`, `trip_stops` | a traveller's private trip | purpose, group size, first and last day, pickup place and pin, notes, the distance worked out from the stops, `cancelled`; stops by day with an optional time (minutes after midnight), a place with an optional point, a note and whether the group stays the night |
| `trip_requests` | a bus asked for a trip | the trip's days, group and distance when asked; REQUESTED, QUOTED, CONFIRMED, DECLINED, WITHDRAWN, COMPLETED; the price, what it includes and the operator's message; unique `(traveller_id, idempotency_key)`; one open request per trip and bus (partial unique index) |
| `trip_reviews` | ratings of a bus and its crew | one per request, the operator's reply, `hidden`; reports share `rental_review_reports`, whose `subject` is VEHICLE or BUS |

Confirming a request locks the trip row, then the bus row, and refuses days the bus is already
confirmed for; an operator's rating counts their vehicles' and buses' reviews
([ADR 0026](adr/0026-trip-planner.md)).

## station_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `stations` | service, wash and charging stations | owner, slug, contact, address, latitude and longitude with a generated `geography(Point)` (GiST index on approved stations), status PENDING, APPROVED, REJECTED or SUSPENDED with a reason, bays (1 to 20), slot length (30 or 60 minutes), rating average and count, `version` |
| `station_types`, `station_services`, `station_chargers`, `station_photos` | what it does and offers | types SERVICE, WASH, CHARGING; services with a stable key, price (null = ask) and minutes; chargers with connector (CCS2, TYPE2, CHADEMO, GBT, TYPE1), kW and how many |
| `station_hours` | opening hours per day | Sri Lanka time, as minutes after midnight; a day with no row is closed |
| `offers` | dated offers | title, price label, photo, `starts_on` to `ends_on` |
| `reviews`, `review_reports` | ratings and reports | one review per `(station_id, author_id)`, the owner's reply, `hidden`; reports OPEN, HIDDEN or DISMISSED, one per reporter |
| `bookings` | requested times | REQUESTED, ACCEPTED, DECLINED, CANCELLED; the service's key and name at the time; unique `(customer_id, idempotency_key)`; one open booking per customer, station and time (partial unique index) |

Accepting a booking and writing a review lock the station row first, so bays are never overbooked
and the average never loses a review ([ADR 0024](adr/0024-station-finder-service.md)).

## assistant_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `assistant_conversations` | chats with Ask MarketWave | owner: `user_id`, or `visitor_key` (a hash of an anonymous browser's id), never both; `title` (the first question); `expires_at` 90 days after the last message for an account, a day anonymously; purged daily |
| `assistant_messages` | questions and answers | `role` USER or ASSISTANT, `content`, `cards` JSONB (what the tools found, shown again when the chat is reopened), `tools` used, `model` ("offline" for search-and-help answers), prompt and completion tokens |
| `knowledge_chunks` | what the assistant quotes | MarketWave's help (shipped with the service) and published guides (from site-service's events), one row per piece of an article (`article_key`, `chunk_index`), `href` to send readers to, `content_hash` (an unchanged piece keeps its vector), `search_vector` (generated, GIN) and `embedding vector(N)` (HNSW, cosine) with its `embedding_model` |

The assistant never queries another service's database: it reads through their APIs as tools
([ADR 0028](adr/0028-ask-marketwave-assistant.md)). Questions per day and the day's tokens are
counters in Redis.

## notification_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `recipients` | who can be emailed | email, name, confirmed, suspended; a copy kept from identity events |
| `notifications` | the in-app feed | category (ACCOUNT, LISTINGS, SAVED_SEARCHES, MESSAGES, PAYMENTS, AUCTIONS, RESERVATIONS, WANTED, STATIONS, RENTALS, TRIPS), type, title, body, link (an app path), image; `read_at`; unique `(source_event_id, user_id)`; feed index `(user_id, created_at, id)` and a partial index on unread |
| `notification_preferences` | channel choices | `(user_id, category)` with in-app and email; only changed choices are stored |
| `email_queue` | outgoing email | IMMEDIATE or DIGEST, `status`, `send_after`, `attempts`, `throttle_key` (one message email per conversation per window) |

Emails are queued in the transaction that consumed the event and sent by one leader-elected job, so
nothing is emailed for a change that rolled back and nothing is lost while SMTP is down
([ADR 0015](adr/0015-notification-channels-and-email-queue.md)). Notifications older than 90 days
are deleted. identity-service's old `email_notifications` setting is no longer used; choices live here.
