"use server";

import { updateTag } from "next/cache";
import { RENTALS_TAG } from "./server";

/**
 * Called after an owner or staff change a vehicle, so the search and the directory show it on
 * the next request rather than after the cache lifetime (vehicle and owner pages are read
 * fresh). It only expires cache entries, never changes data, so it needs no authentication.
 */
export async function refreshRentals(): Promise<void> {
  updateTag(RENTALS_TAG);
}
