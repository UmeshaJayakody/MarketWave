# 0021. Pre-orders: places under a row lock, a stage per person, recorded deposits

- Status: Accepted
- Date: 2026-10-08

## Context

Dealers in Sri Lanka sell many vehicles before they arrive: a batch is ordered from Japan, India
or China, buyers put their names down, and the dealer calls them as the shipment moves. The
earlier "reservations" let any seller collect names on any ad, with one status per request
(new, contacted, accepted, declined). Dealers asked for more: a fixed number of places per
vehicle, a way to tell everyone at once when the ship is late, and a timeline each buyer can
follow. Places are the hard part: when a popular batch opens, many buyers register in the same
seconds, and the last place must go to exactly one of them.

## Decision

- **A pre-order is an ad.** listing-service gains `availability` (in stock or pre-order), the
  month it should arrive and where it comes from. Only a store's ad can be a pre-order (a check
  constraint says so too). The fields travel in the existing listing snapshot, so search-service
  and commerce-service learn about pre-orders from events they already consume.
- **Registrations replace reservations** in commerce-service's `preorders` tables, migrated in
  place: open reservations become active registrations, declined ones removed.
- **Places under a pessimistic row lock.** Registering, cancelling, removing and changing the
  settings all lock the ad's `preorder_settings` row (`SELECT ... FOR UPDATE`, created first if
  missing) before counting the places taken. Registrations for one ad queue up behind the lock;
  other ads are unaffected. An integration test registers 20 buyers at once for 5 places and
  gets exactly 5.
- **A stage per person, on a list the dealer edits.** Each ad has an ordered list of stages
  (defaults from "Registered" to "Delivered"), stored in `preorder_stages`. A registration
  points at a stage by key, so renaming a stage moves nobody. A stage someone is at can't be
  removed, and places can't drop below the people registered. Reaching the last stage completes
  the registration. The dealer can move one person or a whole selection at once.
- **History and messages per registration.** `preorder_updates` records each step with the stage
  name at the time and the dealer's note. A message to everyone is written into each person's
  thread, flagged as a broadcast, with one notification each.
- **Deposits are recorded, never processed.** The buyer pays the dealer directly; the dealer
  records the amount, the date and a reference. MarketWave never holds a buyer's money.
- **Places in search through an event.** Every change publishes `PreorderCapacityChanged`
  (keyed by ad). search-service keeps it in a table of its own, because it can arrive before the
  ad is indexed: the two topics are consumed independently.

## Consequences

- During a rush, registrations for one vehicle are serialized. Each takes milliseconds, and a
  batch rarely has more than a few hundred places, so the queue stays short. Optimistic locking
  (as for bids, ADR 0017) would make most of a rush retry instead.
- Per-person stages fit vehicles that arrive in different batches, at the cost of moving people
  one by one; selecting several and moving them together covers the common case.
- Without payments there are no refunds or payouts to get wrong, and no licence needed to hold
  customer money. Paying a deposit online can come later, either through the dealer's own
  payment account or with a payout process.
- Result cards can show a slightly stale "places left" for as long as a search result stays
  cached. The ad page reads the places from commerce-service directly.
