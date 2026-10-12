# 0022. Signing in on dealer sites through the site's own address

- Status: Superseded by 0023 (signing in with a MarketWave account); the site's own API address stays
- Date: 2026-10-09

## Context

Pre-orders (ADR 0021) need a signed-in buyer, and dealers want buyers to register from their own
website, not only from MarketWave. A dealer's site is another address
(`{handle}.marketwave.lk`, ADR 0005). The refresh token is an httpOnly cookie, host-only,
`SameSite=Strict` and scoped to `/api/v1/auth` on the gateway's address. Calling the gateway
straight from a dealer's site would need CORS with credentials for every dealer address, and it
only works where the two addresses are the same site: not locally (`{handle}.localhost:3000` and
`localhost:8080` are different sites, so the cookie is never sent), and not on the custom domains
planned for later, where it would be a third-party cookie that browsers block.

## Decision

- **The dealer's address is the API's address.** In the browser on a dealer subdomain, the API
  client calls `/api/v1/...` on that same address, and `proxy.ts` passes those requests on to the
  gateway (`API_INTERNAL_URL`). The refresh cookie is set by, and sent to, the dealer's address
  only: a first-party cookie with the same attributes as on MarketWave. Nothing changes in
  identity-service or the gateway.
- **Each dealer address has its own session.** Signing in on one dealer's site doesn't sign the
  buyer in on another, or on MarketWave. It is the same account, so the pre-orders are the same
  everywhere.
- **Email and password only.** Google sign-in is registered for MarketWave's own address; on a
  dealer's site the dialog links to MarketWave to create an account or reset a password.
- **The site does as little as it needs.** It signs in, registers for a pre-order and shows that
  the buyer is registered. Following the stages, messages, confirming an email and managing the
  pre-order stay on MarketWave, linked from the site. Chat and live badges don't open on dealer
  sites.

## Consequences

- No CORS for dealer addresses and no third-party cookies; it works the same locally, on
  subdomains and on custom domains. Sessions aren't shared across dealers: one dealer's site
  can't act for a buyer on another's.
- API calls from dealer sites go through the frontend server, one extra hop. The gateway sees the
  frontend's address, so before deployment its rate-limit key must use the client address from a
  trusted `X-Forwarded-For` (Phase 11).
- Dealer sites run no custom JavaScript (ADR 0008), and that matters more now that a session
  lives on them: any third-party script added later (analytics, pixels) would run beside a
  signed-in buyer, and should stay off the pages that sign in.
- Custom domains (later) work the same way: each gets its own session.
