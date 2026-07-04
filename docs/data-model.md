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
| `garage_items` | My Garage | owned vehicles + last estimate |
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
| `ad_documents` | CQRS read model of ads that have been live | denormalized taxonomy (ids, slugs, names), `search_vector TSVECTOR` (weighted: title/make/model A, city/category B, description C; GIN), `location GEOGRAPHY(Point)` (GiST, from the ad or its city centre), `live` + `source_event_at` for event-time upserts and tombstones ([ADR 0011](adr/0011-search-projection-consistency.md)); trigram indexes for suggestions and typo fallback; all partial on `live` |
| `cities` | gazetteer | city centres for "within 25 km of Kandy" and for ads without coordinates |
| `saved_searches` | saved searches and alerts | criteria in columns (slugs, ranges, point + radius), not JSON, so one SQL statement matches a new ad against all of them (reverse search) |
| `saved_search_matches` | alert dedupe | `(saved_search_id, ad_id)` primary key: one alert per ad per search |
| `order_requests`, `order_matches` | wanted requests (Phase 7) | what a buyer is looking for; matches unique per `(order_request_id, ad_id)` |

Changes from the original design: PostGIS `geography` + GiST instead of a B-tree on `(latitude, longitude)` (radius
queries need a spatial index); **HNSW** instead of IVFFlat (IVFFlat must be built after data exists, and the README
created it on an empty table); embedding dimension comes from configuration because it depends on the model. The
`embedding` column arrives with semantic search (Phase 7).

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
| `conversations` | buyer-seller thread | unique `(ad_id, buyer_id)`, last message preview, per-side unread counts |
| `messages` | messages | `client_message_id` unique per sender (idempotent sends from flaky mobile connections), `type` TEXT/IMAGE/OFFER |

## commerce_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `pricing_rules` | price per country, category, month | resolved by a pricing strategy |
| `entitlements` | ad slots and plans | free monthly quota + purchased slots; consumption is idempotent per ad (replaces `user_ad_quota`) |
| `entitlement_usages` | which ad used which slot | released on compensation |
| `payments` | payment attempts | `idempotency_key` unique, gateway reference, status machine |
| `payment_webhook_events` | raw gateway callbacks | deduplicated, kept for audit |
| `preorders`, `preorder_messages` | reservations on ads | status machine NEW, CONTACTED, ACCEPTED, REJECTED, CANCELLED |
| `auctions`, `bids` | bidding | `auctions.version` for optimistic locking, `current_price`, increment validation |

## notification_db

| Table | Purpose | Notes |
|-------|---------|-------|
| `notifications` | in-app inbox | `type`, title, body, `data JSONB`, `read_at` |
| `notification_preferences` | per user and type | in-app / email toggles |
