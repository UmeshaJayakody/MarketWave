# 0024. Stations in a service of their own, found with PostGIS

- Status: Accepted
- Date: 2026-10-17

## Context

The station finder lists service stations, wash stations and EV charging stations. Owners list
their station, an admin approves it once, and people find stations near them, see services and
prices, chargers, hours and offers, book a time (the owner accepts or declines) and review them.
Stations could have been a kind of dealer store in site-service, or a new service.

## Decision

- **A new station-service** (port 8088, `station_db`, `/api/v1/stations/**` at the gateway).
  Stations share almost nothing with dealer stores: no website, no ads, no staff; instead hours,
  bays, bookings, chargers and reviews. Keeping them apart keeps site-service's store and site
  documents as they are, and lets the finder scale on its own.
- **Radius search in PostGIS.** A station stores its latitude and longitude, and Postgres keeps a
  generated `geography(Point)` column with a GiST index (approved stations only). The finder uses
  `ST_DWithin` for the radius and `ST_Distance` for the distance shown and sorted by. Open now and
  current offers are worked out in the same SQL, so filters and pages agree.
- **Approved once.** A new station is PENDING until an admin approves it or turns it down with a
  reason (the owner fixes it and sends it again). After approval the owner's edits go live
  straight away; reported reviews and a suspension remain staff's tools. Listing is free.
- **Bookings never exceed bays.** A booking asks for one of the station's times (from its opening
  hours and slot length, up to 60 days ahead) with an `Idempotency-Key`. Accepting locks the
  station row (`SELECT ... FOR UPDATE`) and counts accepted bookings at that time against the
  station's bays, so parallel accepts queue up and each sees the ones before it.
- **One review per person per station**, written again to change it. The station's average and
  count are recounted under the same row lock, so concurrent reviews never lose an update. Owners
  reply; anyone reports; moderators hide the review or dismiss the report.
- **Sri Lanka time.** Opening hours, open now and booking times are in Asia/Colombo. Hours are
  stored as minutes after midnight: as `TIME` they went through the UTC JDBC time zone every
  service uses and moved by the server's offset.
- **Events to notification-service** (`marketwave.station.events`, through the outbox): approved,
  turned down, taken down, booking requested, accepted, declined, cancelled, review posted. They
  fall under a new Stations notification category.
- **Station pages are read fresh.** The finder's results are cached briefly, but a station's page
  is read on each request: a cached "not found" outlived the approval in the browser's router
  cache, and owners expect their edits at once. Before approval the page renders in the browser
  for its owner and staff, as a preview.

## Consequences

- One more service and database to run (about 10 JVMs locally).
- A time's capacity holds under concurrency (an integration test accepts six requests for two bays
  at once and gets two), at the cost of serialising accepts per station, which is fine at a
  station's booking rate.
- Requests don't hold a bay: an owner may get more requests than bays for a time and declines the
  rest, with a message suggesting another.
- Customers of dealer websites can't use the finder's account features (their tokens are closed
  by default, ADR 0023); stations are a MarketWave feature.
- No photos of garages or chargers exist in the demo set, so seeded stations show generated logos.
