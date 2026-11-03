import { cacheLife, cacheTag } from "next/cache";
import { cache } from "react";
import { serverGet } from "@/lib/api/server";
import { busQuery } from "./params";
import type { BusDetail, BusQuery, BusSearchResult, TripStats } from "./types";

/** Bus search results. */
export const TRIPS_TAG = "trips";

const NONE: BusSearchResult = { items: [], page: 0, hasMore: false };

/**
 * A bus's page; null when there is none (or it isn't approved). Read on each request, like
 * rental vehicles: a cached "not found" would outlive the approval. One read per request,
 * shared by the metadata and the page.
 */
export const getBus = cache(async (slug: string): Promise<BusDetail | null> =>
  serverGet<BusDetail>(`/api/v1/rentals/trip-buses/${encodeURIComponent(slug)}`));

/** Search results, kept briefly: free days change as travellers confirm trips. */
export async function searchBuses(params: BusQuery): Promise<BusSearchResult> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 120 });
  cacheTag(TRIPS_TAG);
  return (await serverGet<BusSearchResult>(`/api/v1/rentals/trip-buses${busQuery(params)}`)) ?? NONE;
}

/** The best-rated buses, for the trip planner's front page. An outage renders as none, briefly cached. */
export async function topBuses(): Promise<BusSearchResult> {
  "use cache";
  cacheTag(TRIPS_TAG);
  try {
    const result = await serverGet<BusSearchResult>(`/api/v1/rentals/trip-buses${busQuery({ sort: "rating", size: 6 })}`);
    cacheLife({ stale: 60, revalidate: 60, expire: 600 });
    return result ?? NONE;
  } catch {
    cacheLife("seconds");
    return NONE;
  }
}

/** The trip planner in numbers; null while the backend can't answer (briefly cached, so the page still renders). */
export async function getTripStats(): Promise<TripStats | null> {
  "use cache";
  cacheTag(TRIPS_TAG);
  try {
    const stats = await serverGet<TripStats>("/api/v1/rentals/trip-buses/stats");
    if (stats) cacheLife({ stale: 300, revalidate: 300, expire: 3600 });
    else cacheLife("seconds");
    return stats;
  } catch {
    cacheLife("seconds");
    return null;
  }
}
