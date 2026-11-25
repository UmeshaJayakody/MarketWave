import { cacheLife, cacheTag } from "next/cache";
import { cache } from "react";
import { query } from "@/lib/api/query";
import { serverGet, serverGetOr } from "@/lib/api/server";
import { placeName } from "@/lib/listings/filters";
import type { City } from "@/lib/search/types";
import { searchQuery } from "./params";
import type { StationDetail, StationQuery, StationSearchResult, StationStats } from "./types";

/** The finder's results. */
export const STATIONS_TAG = "stations";

/**
 * An approved station's page; null when there is none (or it isn't approved yet). Read on each
 * request, not cached: a station approved or changed a moment ago shows at once, and a cached
 * "not found" would outlive the approval in the browser's router cache. One read per request,
 * shared by the metadata and the page.
 */
export const getStation = cache(async (slug: string): Promise<StationDetail | null> =>
  serverGet<StationDetail>(`/api/v1/stations/${encodeURIComponent(slug)}`));

/** A town from the finder's address ("kandy"), with its point; null when search-service doesn't know it. */
export async function getTown(slug: string): Promise<City | null> {
  "use cache";
  cacheLife("days");
  const cities = await serverGetOr<City[]>(`/api/v1/search/cities${query({ q: placeName(slug) })}`, []);
  return cities.find((city) => city.slug === slug) ?? null;
}

/** The finder's results. Open now and offers change through the day, so they are kept briefly. */
export async function searchStations(params: StationQuery): Promise<StationSearchResult> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 120 });
  cacheTag(STATIONS_TAG);
  return (await serverGet<StationSearchResult>(`/api/v1/stations${searchQuery(params)}`)) ?? { items: [], page: 0, hasMore: false };
}

/** The stations in numbers, for the station pages and the home page; null while station-service is away. */
export async function getStationStats(): Promise<StationStats | null> {
  "use cache";
  cacheTag(STATIONS_TAG);
  try {
    const stats = await serverGet<StationStats>("/api/v1/stations/stats");
    if (stats) cacheLife({ stale: 300, revalidate: 300, expire: 3600 });
    else cacheLife("seconds");
    return stats;
  } catch {
    cacheLife("seconds");
    return null;
  }
}
