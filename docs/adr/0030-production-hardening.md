# 0030. Production readiness: what was hardened, and what was measured

- Status: Accepted
- Date: 2026-10-28

## Context

Before deployment, an audit of the running stack found: eleven services each holding ten database connections against
Postgres's limit of 100 (97 in use while idle); the public gateway serving its metrics to anyone and exposing a
config-refresh endpoint; no security headers on the web pages; nothing stopping a production start with the
development secrets the repository publishes (or the mock payment gateway); no dashboards or alerts; and no
load tests.

## Decision

- **Connection pools of 8 (2 when quiet), Postgres at 200.** Set once in commons-jpa's defaults (`DB_POOL_SIZE`
  per service); the arithmetic and when to add PgBouncer are in the runbook.
- **The gateway's actuator is for MarketWave only.** Health and info stay public (health shows no details); metrics
  only for requests whose visitor address, worked out through the trusted proxies (ADR 0029), is on the private
  network, so Prometheus inside gets in and the same request through the TLS proxy doesn't. The gateway exposes no
  refresh endpoint; config refreshes reach it over the bus.
- **Security headers on every page,** from the frontend: a content security policy listing what the app really uses
  (the API and its WebSocket, object storage, map tiles, Google sign-in, PayHere's checkout, OpenStreetMap's map on
  dealer sites), `frame-ancestors 'self'`, nosniff, a referrer policy, a permissions policy allowing only location,
  and HSTS on HTTPS. Scripts are allowed inline: Next.js needs them, and nonces would make every page dynamic,
  losing the prerendered shells that make pages instant. The rest of the policy still blocks foreign scripts,
  framing, plugins, and form posts elsewhere.
- **Production refuses development secrets.** With the `prod` profile, commons-web stops a service at start while a
  secret still has its published development value, while payments are the mock gateway, or while the session
  cookie may travel over plain HTTP. Every domain service has commons-web, and between them they hold every secret.
- **Monitoring that answers "is it working".** One provisioned Grafana dashboard by service (traffic, errors, the
  95th percentile from latency histograms, database pools, heap, the outbox, AI calls, the assistant's tokens) and
  eight alerts, each with what to check first.
- **Load tests that check correctness as well as speed.** k6 scripts: a browsing mix with response-time and error
  thresholds, and concurrent bidding that then checks the auction's history for lost or doubled bids. Virtual users
  present addresses from the benchmark range, which the gateway believes only from inside the network.

## Consequences

- Inline scripts remain allowed by the policy; an injected inline script would run. Content is rendered as text
  everywhere (no HTML from users or models), which is the real defence.
- The secrets check knows the published development values; a weak value that isn't one of them still passes.
- The measured numbers come from one laptop running everything; they show headroom and correctness, not the
  production machine's limits. Repeat the tests there before launch.
