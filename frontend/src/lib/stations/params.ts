import { query } from "@/lib/api/query";
import { CONNECTORS, TYPES } from "./format";
import type { Connector, StationQuery, StationType } from "./types";

export type UrlParams = Record<string, string | string[] | undefined>;

export const RADII = [5, 10, 25, 50, 100, 200];
export const PAGE_SIZE = 18;
/** How many stations the map shows at once. */
export const MAP_LIMIT = 50;

/**
 * The finder's address: where (near a town as `near`, or around the visitor as `lat`/`lng`,
 * with `radiusKm`), `type`, `connector`, `open=1`, `offers=1`, `q`, `sort=rating`, `view=map`
 * and `page`. Values that aren't ours are dropped.
 */
export interface FinderParams {
  near?: string;
  lat?: number;
  lng?: number;
  radiusKm?: number;
  type?: StationType;
  connector?: Connector;
  open?: boolean;
  offers?: boolean;
  q?: string;
  sort?: "rating";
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

export function finderParamsOf(params: UrlParams): FinderParams {
  const lat = number(one(params, "lat"), -90, 90);
  const lng = number(one(params, "lng"), -180, 180);
  const point = lat != null && lng != null;
  const near = one(params, "near");
  const type = one(params, "type")?.toUpperCase() as StationType | undefined;
  const connector = one(params, "connector")?.toUpperCase() as Connector | undefined;
  return {
    near: !point && near && /^[a-z0-9-]{1,80}$/.test(near) ? near : undefined,
    lat: point ? lat : undefined,
    lng: point ? lng : undefined,
    radiusKm: number(one(params, "radiusKm"), 1, 300),
    type: type && TYPES.includes(type) ? type : undefined,
    connector: connector && CONNECTORS.includes(connector) ? connector : undefined,
    open: one(params, "open") === "1" || undefined,
    offers: one(params, "offers") === "1" || undefined,
    q: one(params, "q")?.slice(0, 80),
    sort: one(params, "sort") === "rating" ? "rating" : undefined,
    view: one(params, "view") === "map" ? "map" : undefined,
    page: number(one(params, "page"), 1, 50),
  };
}

/** The finder's address for some parameters ("/stations" when there are none). */
export function finderHref(params: FinderParams): string {
  const search = new URLSearchParams();
  const set = (key: string, value: string | number | boolean | undefined) => {
    if (value === undefined || value === false || value === "") return;
    search.set(key, value === true ? "1" : String(value));
  };
  set("q", params.q);
  set("near", params.near);
  set("lat", params.lat);
  set("lng", params.lng);
  set("radiusKm", params.near || params.lat != null ? params.radiusKm : undefined);
  set("type", params.type?.toLowerCase());
  set("connector", params.connector?.toLowerCase());
  set("open", params.open);
  set("offers", params.offers);
  set("sort", params.sort);
  set("view", params.view);
  set("page", params.page && params.page > 1 ? params.page : undefined);
  return search.size ? `/stations?${search}` : "/stations";
}

/** What station-service is asked, once a town has been turned into its point. */
export function stationQueryOf(params: FinderParams, point: { lat: number; lng: number } | null): StationQuery {
  const list = params.view !== "map";
  return {
    lat: point?.lat, lng: point?.lng, radiusKm: point ? params.radiusKm ?? 25 : undefined, type: params.type,
    connector: params.connector, openNow: params.open, offers: params.offers, q: params.q,
    sort: params.sort === "rating" ? "rating" : "distance",
    page: list ? (params.page ?? 1) - 1 : 0, size: list ? PAGE_SIZE : MAP_LIMIT,
  };
}

/** URL parameters for station-service's search; false and empty values are left out. */
export function searchQuery(params: StationQuery): string {
  return query({
    lat: params.lat, lng: params.lng, radiusKm: params.radiusKm, type: params.type, connector: params.connector,
    openNow: params.openNow ? "true" : undefined, offers: params.offers ? "true" : undefined, q: params.q || undefined,
    sort: params.sort, page: params.page, size: params.size,
  });
}
