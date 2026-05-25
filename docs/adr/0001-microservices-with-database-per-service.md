# 0001. Microservices with a database per service

- Status: Accepted
- Date: 2026-05-19

## Context

The first prototype had four "services" sharing one database and one schema. Any service could read or write any
table, so the boundaries existed only in folder names, and a schema change in one place could break another service.
The marketplace has clearly separate domains (identity, listings, search, dealer sites, chat, commerce,
notifications) with different load profiles: search and dealer-site reads are heavy, commerce needs strict
consistency, chat holds long-lived connections.

## Decision

Seven domain services, each owning its data in its own Postgres database and login. Services never read another
service's tables. They integrate through synchronous HTTP (through Eureka and client-side load balancing) where a
caller needs an answer now, and through Kafka events everywhere else. A gateway, config server and registry provide
the shared platform. Locally all databases live in one Postgres instance; in production they can be split by load.

## Consequences

- Each service can be scaled, deployed and changed on its own; search can get read replicas without touching commerce.
- Cross-service queries need read models (search-service projects listing events) instead of joins.
- Consistency across services is eventual; sagas replace distributed transactions (see 0004).
- More moving parts to run locally, mitigated by compose profiles and the shared platform libraries.
- A modular monolith would be simpler at today's scale. The split is deliberate for this project; the service
  boundaries would also hold inside a monolith.
