# 0029. The visitor's address, worked out once at the gateway

- Status: Accepted
- Date: 2026-10-28

## Context

Per-visitor limits (comparisons, assistant questions), anonymous view counts and the sessions
list all need the visitor's address. Requests reach the gateway directly, through the frontend
server (dealer sites' API calls, ADR 0022), and in production through a TLS proxy. Spring Cloud
Gateway strips forwarded headers from proxies it doesn't trust, so every service saw the gateway
as the client: all sessions showed one address and the comparison limit was one bucket for
everyone. Trusting X-Forwarded-For as sent would be worse: a browser can write anything in it.

## Decision

- **The gateway decides, once.** A global filter reads X-Forwarded-For from the right: while the
  address in hand belongs to a trusted proxy (`marketwave.gateway.trusted-proxies`, by default
  loopback and the private ranges, where MarketWave's own proxies live), it takes the entry that
  proxy added; the first address that isn't a trusted proxy's is the visitor's. What a browser
  wrote itself sits further left and is never reached.
- **One header carries it on:** `X-MarketWave-Client`, replacing any copy the caller sent. The
  gateway's anonymous rate-limit key uses it too, so a dealer site's visitors no longer share the
  frontend server's bucket.
- **Services take it as the remote address** (commons-web's filter), so `getRemoteAddr()` is the
  visitor everywhere without code in each service. Services are reachable only through the gateway
  on the private network, which is what makes the header trustworthy.

## Consequences

- Production must list its proxies if they aren't on private addresses (`TRUSTED_PROXIES`).
- Locally everything is loopback, so the leftmost X-Forwarded-For is taken: spoofable on a
  developer's machine only.
- Visitors behind one address (an office, a mobile carrier's NAT) share per-address limits;
  signing in gives them their own.
