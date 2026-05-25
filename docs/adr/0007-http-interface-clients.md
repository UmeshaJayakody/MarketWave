# 0007. RestClient HTTP interfaces instead of OpenFeign

- Status: Accepted
- Date: 2026-05-21

## Context

Synchronous calls between services need declarative clients with load balancing, timeouts and resilience.
Spring Cloud OpenFeign is in maintenance mode; Spring Framework now ships HTTP interface clients (`@HttpExchange`)
backed by `RestClient`.

## Decision

Declare clients as `@HttpExchange` interfaces, built from a `@LoadBalanced RestClient.Builder`, with Resilience4j
circuit breakers, retries and bulkheads around the calls, and a token-relay interceptor that forwards the caller's JWT.

## Consequences

- Same declarative style as Feign with first-party support and virtual-thread-friendly blocking I/O.
- Resilience is applied explicitly at the call site (fallbacks are visible in the code).
