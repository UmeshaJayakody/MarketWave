"use server";

import { updateTag } from "next/cache";
import { RENTALS_TAG } from "@/lib/rentals/server";
import { TRIPS_TAG } from "./server";

/**
 * Called after an operator or staff change a bus, or a traveller confirms one, so the search,
 * the front page and the owners' directory show it on the next request. It only expires cache
 * entries, never changes data, so it needs no authentication.
 */
export async function refreshTrips(): Promise<void> {
  updateTag(TRIPS_TAG);
  updateTag(RENTALS_TAG);
}
