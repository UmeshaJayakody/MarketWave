import { cacheLife, cacheTag } from "next/cache";
import { query } from "@/lib/api/query";
import { serverGet } from "@/lib/api/server";
import type { GuideCategory, GuidePage, GuideView } from "./types";

/** Expired by site-service when an article is published, changed or withdrawn. */
export const GUIDES_TAG = "guides";

/** Published articles, newest first. An outage renders as no articles, briefly cached. */
export async function getGuides(category?: GuideCategory, page = 0, size = 12): Promise<GuidePage> {
  "use cache";
  cacheTag(GUIDES_TAG);
  try {
    const result = await serverGet<GuidePage>(`/api/v1/blog/guides${query({ category, page, size })}`);
    cacheLife("minutes");
    return result ?? { items: [], page, size, totalItems: 0, totalPages: 0 };
  } catch {
    cacheLife("seconds");
    return { items: [], page, size, totalItems: 0, totalPages: 0 };
  }
}

/** One published article; null when there is no such article (the page 404s). */
export async function getGuide(slug: string): Promise<GuideView | null> {
  "use cache";
  cacheLife("minutes");
  cacheTag(GUIDES_TAG);
  return serverGet<GuideView>(`/api/v1/blog/guides/${encodeURIComponent(slug)}`);
}
