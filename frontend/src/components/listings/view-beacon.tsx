"use client";

import { useEffect } from "react";
import { listingsApi } from "@/lib/listings/api";

/**
 * Counts a page view from the browser rather than the server render, so cached renders
 * and link prefetches don't count, and bots that don't run scripts mostly don't either.
 * The API deduplicates repeat views from the same visitor.
 */
export function ViewBeacon({ adId }: { adId: string }) {
  useEffect(() => {
    listingsApi.recordView(adId).catch(() => undefined);
  }, [adId]);
  return null;
}
