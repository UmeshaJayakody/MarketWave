import { cacheLife, cacheTag } from "next/cache";
import { cache } from "react";
import { serverGet } from "@/lib/api/server";
import { rentalQuery } from "./params";
import type { HostDirectory, HostPage, RentalQuery, SearchResult, VehicleDetail } from "./types";

/** Rental search results and owners' pages. */
export const RENTALS_TAG = "rentals";

/**
 * A vehicle's page; null when there is none (or it isn't approved). Read on each request, like
 * station pages: a cached "not found" would outlive the approval, and owners expect their edits
 * at once. One read per request, shared by the metadata and the page.
 */
export const getVehicle = cache(async (slug: string): Promise<VehicleDetail | null> =>
  serverGet<VehicleDetail>(`/api/v1/rentals/vehicles/${encodeURIComponent(slug)}`));

/** An owner's page; null until they have a vehicle up for rent. Read on each request, as above. */
export const getOwner = cache(async (slug: string): Promise<HostPage | null> =>
  serverGet<HostPage>(`/api/v1/rentals/owners/${encodeURIComponent(slug)}`));

/** Search results, kept briefly: free days change as owners accept requests. */
export async function searchRentals(params: RentalQuery): Promise<SearchResult> {
  "use cache";
  cacheLife({ stale: 30, revalidate: 30, expire: 120 });
  cacheTag(RENTALS_TAG);
  return (await serverGet<SearchResult>(`/api/v1/rentals/vehicles${rentalQuery(params)}`)) ?? { items: [], page: 0, hasMore: false };
}

/** The owners' directory. An outage (or a build without the backend) renders as none, briefly cached. */
export async function getOwners(city?: string, page = 0): Promise<HostDirectory> {
  "use cache";
  cacheTag(RENTALS_TAG);
  const query = new URLSearchParams();
  if (city) query.set("city", city);
  if (page) query.set("page", String(page));
  try {
    const result = await serverGet<HostDirectory>(`/api/v1/rentals/owners${query.size ? `?${query}` : ""}`);
    cacheLife({ stale: 60, revalidate: 60, expire: 600 });
    return result ?? { items: [], page, hasMore: false };
  } catch {
    cacheLife("seconds");
    return { items: [], page, hasMore: false };
  }
}
