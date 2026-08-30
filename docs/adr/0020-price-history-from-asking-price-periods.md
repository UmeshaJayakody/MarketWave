# 0020. Price history from asking-price periods

- Status: Accepted
- Date: 2026-08-10

## Context

Every ad page shows how the asking price of its spec (same make, model and year, with the same
fuel and gearbox) has moved month by month, from the first such ad on MarketWave to today, and
where this ad sits against it. The read model (`ad_documents`) cannot answer that: it holds the
current state of each ad, overwrites the price when it changes, and only live ads are useful
in it. Sale prices are not known at all; sellers mark ads sold without saying for how much.

## Decision

- **Periods, not snapshots.** search-service keeps `price_observations`: one row per price an
  ad was live at (`live_from`, `live_to`), with the spec columns copied in. Publishing opens a
  period; a price or spec change closes it and opens another; pausing, selling, expiry or
  removal closes it. Rows outlive the ad: they are market history, not an index.
- **Written by the projection, after the read-model write wins.** The same listing events that
  update `ad_documents` drive the periods, in the consumer's transaction. A period is only
  touched when the event is newer than what the row reflects (the event-time rule of
  [ADR 0011](0011-search-projection-consistency.md)), so a replayed or late event can neither
  open a second period nor run one backwards. A unique partial index allows one open period
  per ad.
- **Monthly figures in SQL.** For each calendar month (UTC) from the spec's first period to
  now, every ad live at some point that month counts once, at the last price it asked that
  month; the month gives the average, the 25th and 75th percentiles (the middle half) and the
  ad count. Months without any such ad are left out, and the chart shows them as a gap.
- **Asking prices stand in for sale prices**, and the page says so.
- Answers are cached for ten minutes; the figures move monthly.
- Ads live when this was deployed start their history at their publish date (a backfill in
  the migration).

## Consequences

- Each ad page can show its spec's whole history without scanning old events or keeping a
  separate time-series store; the query reads one index range per spec.
- History starts when MarketWave does: a spec listed for the first time has one month, and the
  page says the history starts there.
- Asking prices run above what cars sell for; the trend is still the market's, and the ad's
  position against the average is a like-for-like comparison.
- The table grows with every price change of every ad, a few rows per ad over its life; old
  periods could be rolled up into monthly rows if it ever matters.
