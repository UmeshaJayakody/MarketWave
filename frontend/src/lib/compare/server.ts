import { cacheLife, cacheTag } from "next/cache";
import { serverGet, ServerApiError } from "@/lib/api/server";
import type { Comparison, PopularComparison } from "./types";

export const COMPARE_TAG = "comparisons";

/** A comparison, or why there isn't one: the facts are read live, so it's never cached. */
export type ComparisonResult =
  | { comparison: Comparison; problem?: undefined }
  | { comparison?: undefined; problem: "NOT_FOUND" | "DIFFERENT_TYPES" | "SAME_AD" };

export async function getComparison(left: string, right: string): Promise<ComparisonResult> {
  try {
    const comparison = await serverGet<Comparison>(`/api/v1/compare/${encodeURIComponent(left)}/${encodeURIComponent(right)}`);
    return comparison ? { comparison } : { problem: "NOT_FOUND" };
  } catch (error) {
    if (error instanceof ServerApiError && error.status === 422) return { problem: "DIFFERENT_TYPES" };
    if (error instanceof ServerApiError && error.status === 400) return { problem: "SAME_AD" };
    throw error;
  }
}

/** The most viewed comparisons. An outage (or a build without the backend) renders as none, briefly cached. */
export async function getPopularComparisons(limit = 6): Promise<PopularComparison[]> {
  "use cache";
  cacheTag(COMPARE_TAG);
  try {
    const popular = await serverGet<PopularComparison[]>(`/api/v1/compare/popular?limit=${limit}`);
    if (popular) cacheLife({ stale: 300, revalidate: 300, expire: 3600 });
    else cacheLife("seconds");
    return popular ?? [];
  } catch {
    cacheLife("seconds");
    return [];
  }
}
