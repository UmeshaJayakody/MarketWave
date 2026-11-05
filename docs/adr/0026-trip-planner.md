# 0026. The trip planner: buses with their crew, private trips, one price for the whole trip

- Status: Accepted
- Date: 2026-10-27

## Context

Groups (tours, pilgrimages, school trips, weddings, staff outings) hire a bus for days at a time,
and the bus always comes with its driver and conductor. What they choose on is the bus and the
crew: years driving, years on buses, licence, safety record, the roads they know. A trip's
price depends on its whole schedule (days, nights away, distance), so operators quote each trip
rather than renting by the day. A traveller's plan is theirs: no one but the operators they ask
should see it.

## Decision

- **Part of rental-service, not a new service.** Operators are rental owners (one profile, one
  public page and one rating for their vehicles and buses), approvals and reviews work the same
  way, and the events share `marketwave.rental.events`, keyed by bus. The trip planner's own
  tables (`trip_crew`, `trip_buses`, `trips`, `trip_stops`, `trip_requests`, `trip_reviews`)
  live in `rental_db` (migration V2).
- **Buses come with their crew.** An operator keeps drivers and conductors; each bus names one of
  each, and a bus can't be listed without them (or with someone else's crew, or the roles mixed).
  Travellers see both on the bus's page. A crew member on a bus can't be removed.
- **A trip is private.** Its schedule (stops by day, times, notes, nights away, the pickup pin) is
  read only by its traveller and by the operators of buses they asked. The distance is worked out
  from the stops' points (straight lines from the pickup, through each stop, and back, times 1.3
  for winding roads), so every operator quotes on the same number.
- **One price for the whole trip.** A request moves from asked to quoted (the operator can change
  the price until it's confirmed) to confirmed, or declined, withdrawn, or done. The bus's rates
  (per km with a daily minimum, plus the crew's daily allowance) suggest a starting price to both
  sides; the operator types the real one.
- **A bus never takes two trips on one day, and a trip never gets two buses.** Confirming locks
  the trip's row and then the bus's (always in that order), and refuses days the bus is already
  confirmed for. The trip's other requests are withdrawn in the same transaction, and their
  operators are told. Asking doesn't hold days; search for "free on these days" checks confirmed
  requests in SQL, as rentals do.
- **Changing a confirmed trip.** The days and a bigger group are fixed once a bus is confirmed
  (the bus was booked for them); the schedule and a smaller group can still change. New days or a
  new group size withdraw the requests still waiting, since the buses were asked about something
  else.
- **Messages and news.** A conversation can be about a trip bus (chat subject `TRIP`, one per
  traveller and bus); notification-service has a Trips category for operators (requests,
  confirmations, withdrawals, reviews) and travellers (prices, refusals, the review prompt).
- **Reviews and reports.** A traveller reviews the bus and its crew once the trip is over. Reports
  of bus reviews share `rental_review_reports` with a `subject` column (VEHICLE or BUS), so
  moderators work one queue; the operator's rating counts both kinds of review.

## Consequences

- Operators answer each trip by hand: there's no instant booking. In exchange the price can fit
  the schedule (mountain roads, nights away, an early start).
- The distance is an estimate; operators who know the roads adjust their price, not the number.
- A traveller who confirms one bus loses the other prices they had; they can ask again if the
  confirmed operator calls it off.
- Payment stays outside MarketWave, as for rentals (ADR 0025).
