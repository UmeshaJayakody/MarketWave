# 0017. Auctions: optimistic bidding, anti-sniping, one closer, a local copy of listings

- Status: Accepted
- Date: 2026-07-11

## Context

Sellers can auction a live ad. Bidders watch the price move live, and the last minutes are when
most bids arrive, often at the same moment. Two bids that read the same price must not both
win. Every bidder must see who leads without learning who they are, the reserve price must stay
secret, and an auction must close on time even with several commerce-service instances running.
Auctions also need to know who owns an ad and whether it is still for sale, without calling
listing-service on every bid.

## Decision

- **Optimistic locking on the auction row.** A bid reads the auction, checks the amount against
  the current price plus the minimum raise, and writes the new price, leader and bid count under
  the row's `version`. If another bid committed first, the write fails, and the bid is retried
  against the new price (up to three times). A bid that is no longer high enough is refused with
  the new minimum, so the bidder can try again.
- **Idempotent bids.** Each bid carries a `clientBidId`, unique per bidder. A retry after a
  timeout returns the original bid instead of placing a second one.
- **Anti-sniping.** A bid in the last two minutes moves the end to two minutes after it, so
  everyone gets a chance to answer.
- **One closer.** A scheduled job closes auctions whose time has passed, every 10 seconds, with a
  ShedLock lease so only one instance runs it. Closing decides the outcome (sold, reserve not met,
  no bids) and publishes `AuctionEnded` through the outbox.
- **Live through the hub.** `BidPlaced` goes through Kafka to chat-service, which pushes it to
  `/topic/auctions/{id}`. Subscribing needs a signed-in user; anonymous viewers poll. The push
  only tells the browser to re-read the auction, so its contents never depend on the push.
- **Masked bidders, secret reserve.** Public views show bidders as `N***l` (the viewer sees
  "You"), and only whether the reserve is met.
- **A local copy of listings.** commerce-service keeps `listings` (owner, title, slug, price,
  live) from listing events, applied in event-time order, in a consumer group of its own so it
  could be rebuilt from the start of the topic. When an ad stops being for sale, bidding on it
  stops.

## Consequences

- Under heavy contention some bids fail after three attempts and are asked to retry. That is
  acceptable for a marketplace auction; pessimistic locking would queue every bidder behind the
  slowest.
- An auction may stay open up to about 10 seconds past its end until the closer runs. The browser
  shows it ended as soon as the clock says so, and late bids are refused by the end-time check.
- The listing copy is eventually consistent: an auction started a moment after an ad goes live
  can briefly be refused as "not found".
- Reservations (preorders) use the same listing copy and the same idempotency approach: one open
  reservation per buyer and ad, an `Idempotency-Key` on creation, and a small state machine that
  says which side may make which move.
