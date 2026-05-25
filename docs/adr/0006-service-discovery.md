# 0006. Eureka for service discovery

- Status: Accepted
- Date: 2026-05-21

## Context

Services call each other and the gateway routes to them. Instances come and go as they scale or restart.

## Decision

Services register with Eureka and callers resolve `lb://<service>` with Spring Cloud LoadBalancer (client-side,
round robin). Prometheus also discovers scrape targets from Eureka.

## Consequences

- Works the same in Docker Compose, on a single VM and on Kubernetes.
- On Kubernetes, cluster DNS and Services already provide discovery; there the registry could be disabled and
  `lb://` replaced by service DNS names (Spring Cloud Kubernetes) without code changes.
