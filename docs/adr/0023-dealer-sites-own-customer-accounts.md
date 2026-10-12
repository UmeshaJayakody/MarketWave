# 0023. Each dealer's website has its own customer accounts

- Status: Accepted
- Date: 2026-10-12

## Context

ADR 0022 let buyers sign in on a dealer's website with their MarketWave account, and sent them to
MarketWave to follow a pre-order. Dealers want their website to stand on its own: visitors sign
up there, everything they do (pre-orders, messages, saved vehicles, notifications, settings)
happens there in the dealer's look, and nothing sends them to MarketWave. The dealer manages it
all from MarketWave, as before, and words and switches the customer pages in the site editor.
Both places show the same ads, and pre-order places are shared.

## Decision

- **An account belongs to MarketWave or to one dealer's site.** identity-service keeps one users
  table; `site_id` (the dealer's store) and `site_handle` mark a site's customer. An email is
  unique per site, so one person can have a MarketWave account and accounts on several dealer
  sites, each signing in only where it was made. Customers hold one role, `CUSTOMER`.
- **The site names itself.** On a dealer's address, `proxy.ts` forwards `/api/v1` to the gateway
  (ADR 0022) and sets `X-MarketWave-Site` to the handle, overwriting anything the browser sent.
  Sign-up, sign-in, refresh and password reset use it to pick the site's accounts; a session only
  refreshes on the address it started on. The header can't do harm when forged: it only reaches
  that site's own customers.
- **Customer tokens are closed by default.** A customer's access token carries `roles:
  [CUSTOMER]` and `site`. commons-security refuses such tokens on every path except each service's
  `customer-paths` (their own pre-orders, conversations, saved vehicles, notifications, profile
  and password). Services check the rest: a customer acts only on their own dealer's ads.
- **The dealer's settings live in the site document.** Feature switches (accounts, pre-orders,
  messages, saved vehicles, notifications, prices, phone, WhatsApp; on unless switched off), the
  sign-in and sign-up pages' photo and words, the account area's welcome and the emails'
  sign-off. site-service publishes them with the site, and a small public endpoint tells
  identity-service and notification-service whether a site takes accounts and how its emails
  look.
- **Emails in the dealer's name.** Verification, password, pre-order and message emails to a
  site's customers carry the dealer's name, logo and colour, link to the dealer's address, and
  take replies to the dealer's email.

## Consequences

- No account or session is shared between MarketWave and dealers, or between dealers, so one
  site can never act for another's customers. The cost: someone who buys from two dealers signs
  up twice.
- The same pre-order, conversation and saved list work from both sides, with no copies. The
  dealer's tables and inbox say which buyers came from their website.
- A new endpoint stays closed to customers until a service lists it: forgetting is safe, not a
  hole.
- Google sign-in stays MarketWave's: each dealer address would need its own registered origin.
- The `/s/{handle}` path fallback shares MarketWave's address and session, so customer pages
  redirect to the dealer's own address, and a MarketWave session there counts for nothing.
- A dealer who switches accounts off closes sign-up and sign-in; existing customers keep their
  data and get back in if accounts are switched on again.
