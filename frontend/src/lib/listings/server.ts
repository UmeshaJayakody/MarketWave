import { cacheLife, cacheTag } from "next/cache";
import { query } from "@/lib/api/query";
import { serverGet } from "@/lib/api/server";
import type { AdFilters } from "./api";
import type { AdCard, AdDetail, Page, Taxonomy, VehicleModel } from "./types";

/**
 * Cached reads for server components. Every visitor sees the same anonymous data, so pages
 * render once and are served from the cache; the viewer's own state (saved hearts) is
 * layered on by client components. Tags let a seller's edit refresh the pages it affects
 * immediately (see actions.ts) instead of waiting out the cache lifetime.
 */
export const adTag = (slug: string) => `ad:${slug}`;
export const ADS_TAG = "ads";

export async function getTaxonomy(): Promise<Taxonomy> {
  "use cache";
  cacheLife("hours");
  cacheTag("taxonomy");
  const taxonomy = await serverGet<Taxonomy>("/api/v1/taxonomy");
  if (!taxonomy) throw new Error("Taxonomy not available");
  return taxonomy;
}

export async function getModels(brandId: number): Promise<VehicleModel[]> {
  "use cache";
  cacheLife("hours");
  cacheTag("taxonomy");
  return (await serverGet<VehicleModel[]>(`/api/v1/taxonomy/brands/${brandId}/models`)) ?? [];
}

/** null when the ad does not exist or is not public (draft, in review, removed). */
export async function getAd(slug: string): Promise<AdDetail | null> {
  "use cache";
  cacheLife("minutes");
  cacheTag(adTag(slug), ADS_TAG);
  return serverGet<AdDetail>(`/api/v1/ads/${encodeURIComponent(slug)}`);
}

export async function searchAds(filters: AdFilters, limit = 24): Promise<Page<AdCard>> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 300 });
  cacheTag(ADS_TAG);
  return (await serverGet<Page<AdCard>>(`/api/v1/ads${query({ ...filters, limit })}`)) ?? { items: [], nextCursor: null };
}

/**
 * Home-page feed. An outage must not break the home page (or the build, which prerenders
 * it), so a failure renders an empty section, cached only briefly so it recovers quickly.
 */
export async function getLatest(limit = 8): Promise<AdCard[]> {
  "use cache";
  cacheTag(ADS_TAG);
  try {
    const ads = (await serverGet<AdCard[]>(`/api/v1/ads/latest${query({ limit })}`)) ?? [];
    cacheLife("minutes");
    return ads;
  } catch {
    cacheLife("seconds");
    return [];
  }
}

/** Other live ads of the same model (falling back to the brand), excluding this one. */
export async function getSimilar(ad: AdDetail, limit = 4): Promise<AdCard[]> {
  "use cache";
  cacheLife("minutes");
  cacheTag(ADS_TAG);
  try {
    const sameModel = await searchAds({ modelId: ad.vehicle.modelId }, limit + 1);
    let items = sameModel.items.filter((card) => card.id !== ad.id);
    if (items.length < limit) {
      const sameBrand = await searchAds({ brandId: ad.vehicle.brandId }, limit * 2);
      const seen = new Set([ad.id, ...items.map((card) => card.id)]);
      items = [...items, ...sameBrand.items.filter((card) => !seen.has(card.id))];
    }
    return items.slice(0, limit);
  } catch {
    return [];
  }
}

/** A dealer's other live ads, newest first, for "More from this dealer" on an ad page. */
export async function getStoreAds(storeId: string, excludeAdId: string, limit = 4): Promise<AdCard[]> {
  "use cache";
  cacheLife("minutes");
  cacheTag(ADS_TAG);
  try {
    const page = await searchAds({ storeId }, limit + 1);
    return page.items.filter((card) => card.id !== excludeAdId).slice(0, limit);
  } catch {
    return [];
  }
}
