# 0016. Ad slots: locked wallets in the saga, idempotent payments, signed gateway callbacks

- Status: Accepted
- Date: 2026-07-07

## Context

Every country gets some free ads per category each month; after that, each ad needs a paid slot.
The decision is made when an ad is submitted, inside the posting saga
([ADR 0004](0004-sagas-not-two-phase-commit.md)): listing-service asks, commerce-service answers.
Two ads submitted at the same moment must not both take the last free slot. Kafka may deliver a
request twice, or replay an old one. Payments go through PayHere, which redirects the buyer's
browser and confirms the outcome to us server to server. Browsers retry and people double-click.

## Decision

- **Prices are rules, not code.** `pricing_rules` hold free ads per month and the slot price per
  country and category, effective from the first of a month, so changes are scheduled ahead. A
  `PricingService` resolves the rule in force (category rule, else the country's default), and
  packs of 1, 5 or 10 slots are priced from it with fixed discounts.
- **One row per seller and category, locked.** Deciding a slot takes the `slot_wallets` row with
  `SELECT ... FOR UPDATE` (created first with `INSERT ... ON CONFLICT DO NOTHING`), then applies
  the policy: a free slot if this month's are not used up, else a bought credit, else none.
  Concurrent submissions for the same seller queue on that row; different sellers never wait for
  each other.
- **Idempotent on the ad.** An ad has at most one open reservation (a partial unique index). A
  redelivered `ListingSubmitted` finds it and answers the same way. Requests older than an hour
  are ignored, and listing-service re-asks for ads still waiting after two minutes, so a lost
  message delays an ad without losing it.
- **No slot is an answer, not an error.** `SlotRejected` moves the ad to `PAYMENT_REQUIRED`.
  When credits are bought, waiting ads get them oldest first, in the same transaction, and each
  gets a `SlotReserved`. Deleting an ad before approval releases its slot (compensation).
- **Payments take an `Idempotency-Key`.** The key is unique per person. Repeating a request with
  the same key returns the original payment; reusing a key for a different purchase (a different
  request hash) is a 409.
- **Only the gateway's signed callback completes a payment.** The return page only shows the
  status. PayHere's notification is checked against its MD5 signature (merchant secret), stored
  as received in `payment_webhook_events` with what we made of it, and applied once. Payment
  succeeded, credits added, waiting ads served and `PaymentSucceeded` written to the outbox all
  happen in one transaction.
- **The gateway is a strategy.** `PaymentGateway` has a PayHere adapter and a mock that signs the
  same way and offers a test page, chosen by `PAYMENT_GATEWAY`. Local runs and tests need no
  merchant account.

## Consequences

- A seller's slot decisions are serialised. That is cheap: the lock is held for a few
  milliseconds, and only that seller's submissions contend for it.
- An ad can wait in `SUBMITTED` briefly while commerce decides; the UI says so.
- Every gateway callback is kept, including forged or late ones, which helps with support and
  audits but needs a retention policy before production.
- Refunds and dealer subscription plans are not built yet. They would be further ledger reasons
  and products on the same wallet and payment tables.
