import { cacheLife, cacheTag } from "next/cache";
import { query } from "@/lib/api/query";
import { serverGet } from "@/lib/api/server";
import { ADS_TAG } from "@/lib/listings/server";
import type { AdPriceInsight, Facets, PriceHistory, SearchResult, SearchStats } from "./types";

/**
 * Cached search-service reads for server components, keyed by the page's own parameters.
 * Short lifetimes: listings change constantly, but popular searches are asked for far more
 * often than every 30 seconds, so most visitors still get a cached page.
 */
export async function searchAds(params: Record<string, string>, limit = 24): Promise<SearchResult> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 300 });
  cacheTag(ADS_TAG);
  return (await serverGet<SearchResult>(`/api/v1/search/ads${query({ ...params, limit })}`)) ?? {
    items: [],
    nextCursor: null,
    sort: "NEWEST",
    match: "EXACT",
  };
}

export async function getFacets(params: Record<string, string>): Promise<Facets | null> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 300 });
  cacheTag(ADS_TAG);
  try {
    return await serverGet<Facets>(`/api/v1/search/facets${query(params)}`);
  } catch {
    // Counts are a nicety: the page still works without them.
    return null;
  }
}

/** How an ad's price compares with similar ads; null when there is no sure answer or search is down. */
export async function getPriceInsight(adId: string): Promise<AdPriceInsight | null> {
  "use cache";
  cacheLife({ stale: 300, revalidate: 300, expire: 3600 });
  cacheTag(ADS_TAG);
  try {
    return await serverGet<AdPriceInsight>(`/api/v1/insights/ads/${adId}`);
  } catch {
    return null;
  }
}

/** The monthly asking prices of the ad's spec; null when there are none or search is down. */
export async function getPriceHistory(adId: string): Promise<PriceHistory | null> {
  "use cache";
  cacheLife({ stale: 300, revalidate: 600, expire: 3600 });
  cacheTag(ADS_TAG);
  try {
    return await serverGet<PriceHistory>(`/api/v1/insights/ads/${adId}/history`);
  } catch {
    return null;
  }
}

/** Home-page counts. Like the latest-ads section, an outage renders without them. */
export async function getStats(country = "LK"): Promise<SearchStats | null> {
  "use cache";
  cacheTag(ADS_TAG);
  try {
    const stats = await serverGet<SearchStats>(`/api/v1/search/stats${query({ country })}`);
    cacheLife("minutes");
    return stats;
  } catch {
    cacheLife("seconds");
    return null;
  }
}
