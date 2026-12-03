import { query } from "@/lib/api/query";
import type { UrlParams } from "@/lib/rentals/params";
import { AMENITIES } from "./format";
import type { Amenity, BusQuery } from "./types";

export const PAGE_SIZE = 18;

/**
 * The bus search's address: where (`near` a town, or `lat`/`lng`, with `radiusKm`), the trip's
 * days (`from`, `to`), `seats` (the group), `amenities` ("air-conditioning,wifi"), `maxPerKm`,
 * `q`, `sort` (price, rating or seats) and `page`. `trip` carries the traveller's trip, so
 * "Ask this bus" on a result knows which one.
 */
export interface BusParams {
  near?: string;
  lat?: number;
  lng?: number;
  radiusKm?: number;
  from?: string;
  to?: string;
  seats?: number;
  amenities?: Amenity[];
  maxPerKm?: number;
  q?: string;
  sort?: "price" | "rating" | "seats";
  page?: number;
  trip?: string;
}

const one = (params: UrlParams, key: string) => {
  const value = params[key];
  const text = Array.isArray(value) ? value[0] : value;
  return text?.trim() || undefined;
};

const number = (text: string | undefined, min: number, max: number) => {
  const value = text == null ? NaN : Number(text);
  return Number.isFinite(value) && value >= min && value <= max ? value : undefined;
};

const DATE = /^\d{4}-\d{2}-\d{2}$/;
const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/** "air-conditioning" -> AIR_CONDITIONING, and back. */
export const amenityOf = (slug: string) => {
  const value = slug.toUpperCase().replace(/-/g, "_") as Amenity;
  return AMENITIES.includes(value) ? value : undefined;
};
export const amenitySlug = (amenity: Amenity) => amenity.toLowerCase().replace(/_/g, "-");

export function busParamsOf(params: UrlParams): BusParams {
  const lat = number(one(params, "lat"), -90, 90);
  const lng = number(one(params, "lng"), -180, 180);
  const point = lat != null && lng != null;
  const near = one(params, "near");
  const from = one(params, "from");
  const to = one(params, "to");
  const dates = from && to && DATE.test(from) && DATE.test(to) && from <= to;
  const amenities = (one(params, "amenities") ?? "").split(",").map((slug) => amenityOf(slug.trim())).filter((a): a is Amenity => Boolean(a));
  const sort = one(params, "sort");
  const trip = one(params, "trip");
  return {
    near: !point && near && /^[a-z0-9-]{1,80}$/.test(near) ? near : undefined,
    lat: point ? lat : undefined,
    lng: point ? lng : undefined,
    radiusKm: number(one(params, "radiusKm"), 1, 300),
    from: dates ? from : undefined,
    to: dates ? to : undefined,
    seats: number(one(params, "seats"), 1, 80),
    amenities: amenities.length ? [...new Set(amenities)] : undefined,
    maxPerKm: number(one(params, "maxPerKm"), 1, 100_000),
    q: one(params, "q")?.slice(0, 80),
    sort: sort === "price" || sort === "rating" || sort === "seats" ? sort : undefined,
    page: number(one(params, "page"), 1, 50),
    trip: trip && UUID.test(trip) ? trip : undefined,
  };
}

/** The search's address for some parameters ("/trips/buses" when there are none). */
export function busesHref(params: BusParams): string {
  const search = new URLSearchParams();
  const set = (key: string, value: string | number | undefined) => {
    if (value === undefined || value === "") return;
    search.set(key, String(value));
  };
  set("q", params.q);
  set("near", params.near);
  set("lat", params.lat);
  set("lng", params.lng);
  set("radiusKm", params.near || params.lat != null ? params.radiusKm : undefined);
  set("from", params.from);
  set("to", params.to);
  set("seats", params.seats);
  set("amenities", params.amenities?.length ? params.amenities.map(amenitySlug).join(",") : undefined);
  set("maxPerKm", params.maxPerKm);
  set("sort", params.sort);
  set("page", params.page && params.page > 1 ? params.page : undefined);
  set("trip", params.trip);
  return search.size ? `/trips/buses?${search}` : "/trips/buses";
}

/** What rental-service is asked, once a town has been turned into its point. */
export function busQueryOf(params: BusParams, point: { lat: number; lng: number } | null): BusQuery {
  return {
    lat: point?.lat, lng: point?.lng, radiusKm: point ? params.radiusKm ?? 100 : undefined, from: params.from, to: params.to,
    seats: params.seats, amenities: params.amenities, maxPerKm: params.maxPerKm, q: params.q, sort: params.sort ?? "distance",
    page: (params.page ?? 1) - 1, size: PAGE_SIZE,
  };
}

/** URL parameters for rental-service's bus search; empty values are left out, amenities repeat. */
export function busQuery(params: BusQuery): string {
  const base = query({
    lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, from: params.from, to: params.to, seats: params.seats,
    maxPerKm: params.maxPerKm, q: params.q || undefined, sort: params.sort, page: params.page, size: params.size,
  });
  const amenities = (params.amenities ?? []).map((amenity) => `amenities=${amenity}`).join("&");
  if (!amenities) return base;
  return base ? `${base}&${amenities}` : `?${amenities}`;
}
