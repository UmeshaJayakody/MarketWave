import { query } from "@/lib/api/query";
import { CATEGORIES } from "./format";
import type { RentalQuery, Transmission, VehicleCategory } from "./types";

export type UrlParams = Record<string, string | string[] | undefined>;

export const PAGE_SIZE = 18;
export const MAP_LIMIT = 60;

/**
 * The rentals search address: where (`near` a town, or `lat`/`lng` around the visitor, with
 * `radiusKm`), `category` ("van", "three-wheeler"), the days (`from`, `to`), `driver` ("self" or
 * "with"), `seats`, `transmission`, `maxRate`, `q`, `sort` (price or rating), `view=map` and `page`.
 */
export interface RentalParams {
  near?: string;
  lat?: number;
  lng?: number;
  radiusKm?: number;
  category?: VehicleCategory;
  from?: string;
  to?: string;
  driver?: "self" | "with";
  seats?: number;
  transmission?: Transmission;
  maxRate?: number;
  q?: string;
  sort?: "price" | "rating";
  view?: "map";
  page?: number;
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

/** "three-wheeler" -> THREE_WHEELER, and back. */
export const categoryOf = (slug: string | undefined) => {
  const value = slug?.toUpperCase().replace(/-/g, "_") as VehicleCategory | undefined;
  return value && CATEGORIES.includes(value) ? value : undefined;
};
export const categorySlug = (category: VehicleCategory) => category.toLowerCase().replace(/_/g, "-");

export function rentalParamsOf(params: UrlParams): RentalParams {
  const lat = number(one(params, "lat"), -90, 90);
  const lng = number(one(params, "lng"), -180, 180);
  const point = lat != null && lng != null;
  const near = one(params, "near");
  const from = one(params, "from");
  const to = one(params, "to");
  const dates = from && to && DATE.test(from) && DATE.test(to) && from <= to;
  const transmission = one(params, "transmission")?.toUpperCase();
  const driver = one(params, "driver");
  const sort = one(params, "sort");
  return {
    near: !point && near && /^[a-z0-9-]{1,80}$/.test(near) ? near : undefined,
    lat: point ? lat : undefined,
    lng: point ? lng : undefined,
    radiusKm: number(one(params, "radiusKm"), 1, 300),
    category: categoryOf(one(params, "category")),
    from: dates ? from : undefined,
    to: dates ? to : undefined,
    driver: driver === "self" || driver === "with" ? driver : undefined,
    seats: number(one(params, "seats"), 1, 80),
    transmission: transmission === "AUTOMATIC" || transmission === "MANUAL" ? transmission : undefined,
    maxRate: number(one(params, "maxRate"), 100, 10_000_000),
    q: one(params, "q")?.slice(0, 80),
    sort: sort === "price" || sort === "rating" ? sort : undefined,
    view: one(params, "view") === "map" ? "map" : undefined,
    page: number(one(params, "page"), 1, 50),
  };
}

/** The search's address for some parameters ("/rentals" when there are none). */
export function rentalsHref(params: RentalParams): string {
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
  set("category", params.category && categorySlug(params.category));
  set("from", params.from);
  set("to", params.to);
  set("driver", params.driver);
  set("seats", params.seats);
  set("transmission", params.transmission?.toLowerCase());
  set("maxRate", params.maxRate);
  set("sort", params.sort);
  set("view", params.view);
  set("page", params.page && params.page > 1 ? params.page : undefined);
  return search.size ? `/rentals?${search}` : "/rentals";
}

/** What rental-service is asked, once a town has been turned into its point. */
export function rentalQueryOf(params: RentalParams, point: { lat: number; lng: number } | null): RentalQuery {
  const list = params.view !== "map";
  return {
    lat: point?.lat, lng: point?.lng, radiusKm: point ? params.radiusKm ?? 50 : undefined, category: params.category,
    from: params.from, to: params.to,
    driver: params.driver === "self" ? "SELF_DRIVE" : params.driver === "with" ? "WITH_DRIVER" : undefined,
    seats: params.seats, transmission: params.transmission, maxRate: params.maxRate, q: params.q,
    sort: params.sort ?? "distance", page: list ? (params.page ?? 1) - 1 : 0, size: list ? PAGE_SIZE : MAP_LIMIT,
  };
}

/** URL parameters for rental-service's search; empty values are left out. */
export function rentalQuery(params: RentalQuery): string {
  return query({
    lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, category: params.category, from: params.from, to: params.to,
    driver: params.driver, seats: params.seats, transmission: params.transmission, maxRate: params.maxRate,
    q: params.q || undefined, sort: params.sort, page: params.page, size: params.size,
  });
}
