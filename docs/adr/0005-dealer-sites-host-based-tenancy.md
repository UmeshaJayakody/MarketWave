# 0005. Dealer sites through host-based tenancy in one Next.js app

- Status: Accepted
- Date: 2026-05-19

## Context

Every dealer gets their own website. Options: generate a static site per dealer, run a separate app per dealer, or
serve all dealers from one app that routes by hostname.

## Decision

One Next.js app. `proxy.ts` resolves the tenant from the `Host` header (`{handle}.<root-domain>`) or the
`/s/{handle}` path fallback and rewrites to `/sites/{handle}/...`. Pages are rendered from the dealer's published site
document through a block registry, cached per dealer with `use cache` + `cacheTag`, and revalidated when the dealer
publishes. Wildcard DNS and a wildcard TLS certificate cover all subdomains. Custom domains come later as a premium
feature (TXT verification + on-demand TLS).

## Consequences

- One deployment serves every dealer; a new dealer is a database row, not infrastructure.
- Dealers share the component library, so platform improvements reach every site.
- Locally, `*.localhost` resolves without DNS setup, so subdomains work out of the box.
- One noisy dealer shares capacity with others; caching and rate limits contain this.
