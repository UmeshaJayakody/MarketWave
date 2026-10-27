import { cacheLife, cacheTag } from "next/cache";
import { query } from "@/lib/api/query";
import { serverGet } from "@/lib/api/server";
import { ADS_TAG } from "@/lib/listings/server";
import type { Facets, SearchResult } from "@/lib/search/types";
import type { BlogPostSummary, BlogPostView, PublishedSite, StoreCard } from "./types";

/**
 * Cached reads for dealer websites. Each site's pages share the tag site:{handle}, which
 * site-service revalidates (through /api/revalidate) whenever the dealer publishes, edits
 * the profile or the blog, so pages can be cached for hours and still update at once.
 */
export const siteTag = (handle: string) => `site:${handle.toLowerCase()}`;

/** null when there is no such (active) store. */
export async function getPublishedSite(handle: string): Promise<PublishedSite | null> {
  "use cache";
  cacheLife("hours");
  cacheTag(siteTag(handle));
  return serverGet<PublishedSite>(`/api/v1/sites/${encodeURIComponent(handle)}`);
}

/** A store's live ads (search-service), refreshed with the ads tag. */
export async function getStoreAds(storeId: string, params: Record<string, string>, limit: number): Promise<SearchResult> {
  "use cache";
  cacheLife({ stale: 60, revalidate: 60, expire: 600 });
  cacheTag(ADS_TAG, `store:${storeId}`);
  try {
    return (await serverGet<SearchResult>(`/api/v1/search/ads${query({ ...params, storeId, limit })}`)) ?? empty();
  } catch {
    return empty();
  }
}

export async function getStoreFacets(storeId: string): Promise<Facets | null> {
  "use cache";
  cacheLife({ stale: 60, revalidate: 60, expire: 600 });
  cacheTag(ADS_TAG, `store:${storeId}`);
  try {
    return await serverGet<Facets>(`/api/v1/search/facets${query({ storeId })}`);
  } catch {
    return null;
  }
}

export async function getSitePosts(handle: string, limit: number): Promise<BlogPostSummary[]> {
  "use cache";
  cacheLife("hours");
  cacheTag(siteTag(handle));
  try {
    return (await serverGet<BlogPostSummary[]>(`/api/v1/sites/${encodeURIComponent(handle)}/posts${query({ limit })}`)) ?? [];
  } catch {
    return [];
  }
}

export async function getSitePost(handle: string, slug: string): Promise<BlogPostView | null> {
  "use cache";
  cacheLife("hours");
  cacheTag(siteTag(handle));
  return serverGet<BlogPostView>(`/api/v1/sites/${encodeURIComponent(handle)}/posts/${encodeURIComponent(slug)}`);
}

export async function getDealerDirectory(q?: string, city?: string): Promise<StoreCard[]> {
  "use cache";
  cacheLife("minutes");
  cacheTag("dealers");
  try {
    return (await serverGet<StoreCard[]>(`/api/v1/stores${query({ q, city })}`)) ?? [];
  } catch {
    cacheLife("seconds");
    return [];
  }
}

function empty(): SearchResult {
  return { items: [], nextCursor: null, sort: "NEWEST", match: "EXACT" };
}
