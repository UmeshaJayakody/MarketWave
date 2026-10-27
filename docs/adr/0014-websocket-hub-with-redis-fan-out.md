# 0014. One WebSocket hub, scaled out with Redis pub/sub

- Status: Accepted
- Date: 2026-07-05

## Context

Buyers and sellers chat about ads, and people expect new messages, "typing…", "Seen" and new
notifications to appear without reloading. Later phases add live auction bids. A WebSocket stays open
on one server instance, but the event that should reach it (a message sent over HTTP, a Kafka event)
can be handled by any instance of any service. Running several hub instances behind a load balancer
must work from day one.

## Decision

- **One hub, in chat-service.** Browsers open one STOMP-over-WebSocket connection (`/ws`, through the
  gateway) and subscribe to their own `/user/queue/events`. There are no shared topics, so nobody can
  listen in on someone else's conversations. Other services never hold sockets; they publish events,
  and the hub relays the ones meant for browsers (notification-service's `NotificationCreated` now,
  commerce's bids later).
- **Messages are sent over HTTP, not the socket.** `POST /conversations/{id}/messages` with a
  client-generated `clientMessageId` is idempotent (a retry returns the original), rate limited at the
  gateway, and easy to test. The socket only carries pushes from the server, plus best-effort typing
  signals from the browser.
- **Authentication on STOMP CONNECT.** Browsers cannot set headers on the WebSocket handshake, so the
  handshake is public and the CONNECT frame carries `Authorization: Bearer <access token>`, verified
  locally against identity-service's JWKS like any HTTP request. Frames sent after the token expires
  are refused, and the client reconnects with a fresh token.
- **Fan-out through Redis pub/sub.** Each instance runs Spring's simple in-memory broker for the
  connections it holds. A push is published once to the `marketwave:realtime` channel; every instance
  receives it and delivers to the users connected to it. No STOMP broker relay (RabbitMQ, ActiveMQ) is
  needed.
- **Pushes are hints, the API is the truth.** Redis pub/sub is fire-and-forget: an instance that is
  restarting misses messages. Browsers therefore reload conversations and counts after every
  (re)connect, and a push only updates what is already loaded. Pushes go out only after the
  transaction that produced them commits.
- **Presence in Redis with expiring claims.** Each instance claims `presence:{userId}` (one hash field
  per instance, holding an expiry time) for the users it holds, and renews the claims every 20 seconds.
  A crashed instance's claims expire within a minute. Presence decides whether a new message also
  needs an email (`MessageSent.recipientConnected`).

## Consequences

- Hub instances can be added or removed freely. Each push costs one Redis publish, received by every
  instance; at very large scale, partitioning users across channels would cut the work per instance.
- A message is ordered by a per-conversation sequence number, assigned under a row lock
  (`SELECT ... FOR UPDATE`): two people replying at once queue for milliseconds instead of one
  failing with an optimistic-lock error. Unread counts and "Seen" are counters on the same row.
- A connection opened with a token that later expires keeps receiving pushes until it closes. That
  window is bounded by how long the tab stays open. Revoking a session takes effect on the next
  reconnect.
- Starting a conversation calls listing-service once (with a circuit breaker) to check that the ad is
  live and find its seller. Nothing on the message path calls another service.
