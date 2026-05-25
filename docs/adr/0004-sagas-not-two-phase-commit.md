# 0004. Sagas instead of two-phase commit

- Status: Accepted
- Date: 2026-05-20

## Context

Some operations span services: submitting an ad needs a slot from commerce-service, and a payment must grant
entitlements and notify users. Two-phase commit across services would couple their availability (one slow
participant blocks all) and is not supported by Kafka-based integration.

## Decision

Use choreography sagas: each service performs a local transaction and publishes an event; the next service reacts.
Failures trigger compensating events (for example `ListingRemoved` releases a reserved slot). Each step is idempotent
so redelivery is safe.

## Consequences

- Services stay available independently; there are no distributed locks.
- Intermediate states are visible (an ad can be `SUBMITTED` while commerce decides), so the UI shows them.
- The flow is spread across services; the sequence diagrams in docs/architecture.md and end-to-end traces make it
  followable. If flows grow complex, an orchestrator can replace choreography for that flow.
