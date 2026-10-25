# 0025. Vehicle rentals: owners' pages, days that never double-book, payment outside

- Status: Accepted
- Date: 2026-10-21

## Context

Owners want to rent out their vehicles through MarketWave, with or without a driver, and
renters want to find one near them that is free on their days, see the price, ask, and talk to
the owner. Rental businesses want a page of their own, like dealers. A rental is not a sale: it
has days, a calendar per vehicle, a driver option and a deposit.

## Decision

- **A new rental-service** (port 8089, `rental_db` with PostGIS, `/api/v1/rentals/**`). Rentals
  share nothing with ads but the vehicle's make and model; keeping them apart keeps listing-
  service's lifecycle (slots, moderation, auctions) out of renting.
- **Owners have a profile, vehicles are approved.** One rental profile per account (a business
  or a person) gives the public owner page and the directory. Each vehicle is approved by an
  admin once; after that the owner's edits go live, and the owner can pause it.
- **The price is worked out, not typed.** Daily rate, an optional weekly rate (full weeks at it,
  the days after never more than a week), the driver's daily rate, kilometres included and the
  extra-km rate, and a deposit. A request keeps the price it was quoted, so later rate changes
  don't touch it. Rental days are the return day minus the pickup day; a same-day rental is one.
- **Days never double-book.** A request doesn't hold days. Accepting locks the vehicle's row and
  refuses days that overlap an accepted booking or a range the owner blocked, so of any requests
  for overlapping days, accepted at once, only one goes through. Search for "free on these days"
  checks the same in SQL (`NOT EXISTS` over accepted bookings and blocks).
- **Payment outside MarketWave.** Renters pay the owner directly. The owner records the deposit
  (amount, reference, day), as with pre-orders, and marks the rental returned; then the renter can
  review it. A review is one per booking, so only real renters review.
- **Messages through chat-service.** A conversation's subject is an ad or a rental vehicle
  (`subject_type`); chat-service reads the vehicle's title, owner and picture from rental-service
  through Eureka behind its own circuit breaker.
- **Dates, not instants.** Days are `DATE` columns; pickup and return times are minutes after
  midnight in Sri Lanka time, since `TIME` columns move by the server's offset (ADR 0024).

## Consequences

- Owners may get requests for days that are already taken (the request was made before another
  was accepted); accepting refuses them with a clear message, and the calendar shows taken days
  before anyone asks.
- Same-day turnover isn't possible: the return day is taken by the rental that ends on it.
- With no online payment there are no refunds or payouts to run, but MarketWave can't guarantee a
  deposit; the renter's record of it is the owner's word.
- Rentals are a MarketWave feature: dealer websites' customer accounts don't reach them.
