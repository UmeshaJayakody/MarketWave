# 0013. listing-service keeps its own copy of store membership

- Status: Accepted
- Date: 2026-06-28

## Context

Dealer staff post ads on behalf of their store, and the ad page shows which dealer sells the vehicle. Stores and their
members belong to site-service. listing-service needs two answers it does not own: "may this user post ads for this
store?" (on every ad creation) and "what is this store called, and where is its website?" (on every ad page).

Asking site-service over HTTP each time couples ad posting to site-service's availability and adds a network hop to
the hottest read path in the product.

## Decision

Event-carried state transfer. site-service publishes `StoreCreated` (store and owner) and `StoreUpdated` (profile)
through its outbox to `marketwave.site.events`, keyed by store ID. listing-service consumes them with the idempotent
consumer from `commons-events` and upserts a small local copy: `stores` (id, handle, name, logo, city) and
`store_members` (store, user, role). Creating an ad with a `storeId` checks that copy (OWNER or MANAGER may post) and
the ad page joins it for the "Sold by dealer" card.

## Consequences

- Posting an ad and showing it never wait on site-service; site-service can be down without breaking the marketplace.
- The copy is eventually consistent: a store opened a moment ago may not be usable for ads for a second or two.
  The UI opens the editor first, so in practice the event has arrived before the dealer posts an ad.
- Only the fields listing-service needs are copied; site-service stays the source of truth and the copy can be rebuilt
  by replaying the topic.
- Staff changes (adding or removing members) and suspensions need their own events (`StoreMemberChanged`,
  `StoreSuspended`) when those features arrive; until then, membership changes only through store creation.
