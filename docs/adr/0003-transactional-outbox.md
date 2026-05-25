# 0003. Transactional outbox for every published event

- Status: Accepted
- Date: 2026-05-20

## Context

Writing to the database and then sending to Kafka is a dual write: if the commit succeeds and the send fails (or the
process dies in between), consumers never hear about the change; if the send happens first and the commit fails,
consumers act on something that never happened.

## Decision

Services write events into an `outbox_events` table in the same transaction as the state change
(`DomainEventPublisher`, `Propagation.MANDATORY`, so calling it outside a transaction fails fast). A relay polls
unpublished rows in order and sends them with an idempotent producer (`acks=all`). ShedLock makes the relay
leader-elected across replicas, which preserves order. Consumers record handled event IDs in `processed_events` in
the same transaction as their own changes (idempotent consumer).

## Consequences

- An event is published if and only if its transaction committed; delivery is at-least-once and consumers dedupe.
- Adds polling latency (sub-second by default) and an extra table per service.
- Trace context is stored with the event, so the trace continues across the asynchronous hop.
- Change-data capture (Debezium) could replace polling later without changing producers or consumers.
