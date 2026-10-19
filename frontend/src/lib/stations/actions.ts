"use server";

import { updateTag } from "next/cache";
import { STATIONS_TAG } from "./server";

/**
 * Called after an owner or staff change a station, its offers or its reviews, so the finder
 * shows the change on the next request rather than after the cache lifetime (station pages
 * are read fresh). It only expires cache entries, never changes data, so it needs no
 * authentication.
 */
export async function refreshFinder(): Promise<void> {
  updateTag(STATIONS_TAG);
}
