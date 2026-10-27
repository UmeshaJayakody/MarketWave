# 0011. Event-time upserts and tombstones keep the search read model correct

- Status: Accepted
- Date: 2026-06-16

## Context

search-service builds its read model (`ad_documents`) from listing events. Kafka delivers at least once: a consumer can
see the same event twice, and after a retry, a redelivery from the dead-letter topic or a full replay, it can see an
older event after a newer one. Events for one ad share a partition (the ad ID is the key), so they usually arrive in
order, but "usually" is not enough: a late `ListingPublished` must never bring back an ad that was sold or removed.

The read model must also be rebuildable. A new projection, a schema change or a lost database should be fixed by
replaying events, not by a one-off migration script that reads listing-service's database.

## Decision

- **Idempotent consumer.** Every event is claimed in `processed_events` in the same transaction as its effect, so a
  duplicate does nothing.
- **Last writer wins by event time, not arrival time.** Each row stores `source_event_at`, the time of the event that
  last changed it. Upserts and withdrawals are conditional (`ON CONFLICT ... DO UPDATE ... WHERE source_event_at <
  EXCLUDED.source_event_at`), so an older event cannot overwrite a newer state.
- **Tombstones.** Unpublishing or removing an ad keeps its row with `live = false` instead of deleting it, so the
  comparison above still has something to compare against. A daily ShedLock job deletes tombstones after 30 days,
  well past the topic's retention, when no older event for that ad can still arrive.
- **Rebuild by replay.** The consumer group starts from the earliest offset. A fresh search database is filled by
  replaying the listing topic. Fields added to events later (for example taxonomy slugs) get defaults derived from
  older fields (tolerant reader), so old events stay usable.
- **Alerts only for news.** Saved-search alerts fire only when a `ListingPublished` actually changes the read model,
  and each (saved search, ad) pair is recorded once, so replays and re-publications do not alert again.

## Consequences

- The read model is eventually consistent: an approved ad shows up in search a moment later (outbox relay, then
  consumer). The UI does not promise instant visibility. The ad page reads listing-service directly and is current.
- Ordering depends on producer clocks within one service (listing-service's outbox timestamps), which is safe here
  because all events for an ad come from that one service.
- Topic retention bounds a pure replay. To rebuild beyond it, listing-service would need a snapshot export (or a
  compacted changelog topic); noted for the production-readiness phase.
