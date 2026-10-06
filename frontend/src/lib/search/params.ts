import type { AdCard } from "@/lib/listings/types";
import type { SearchHit } from "./types";

/**
 * The /vehicles URL parameters search-service understands. The page forwards its URL as is,
 * so these names are shared by the address bar, the API and saved searches.
 */
export const FILTER_PARAMS = [
  "q", "category", "brand", "model", "body", "fuel", "transmission", "condition", "yearMin", "yearMax",
  "priceMin", "priceMax", "mileageMax", "city", "near", "lat", "lng", "radiusKm", "storeId", "availability",
] as const;

/**
 * Parameters that change the results but are not filters. smart=1 marks keywords left over
 * from a typed sentence: if nothing matches them, the sentence's filters alone are shown.
 */
export const RESULT_PARAMS = [...FILTER_PARAMS, "sort", "match", "smart"] as const;

export type UrlParams = Record<string, string | string[] | undefined>;

/** The filter and sort parameters of a page URL, as plain strings. */
export function searchParamsOf(params: UrlParams | URLSearchParams, keys: readonly string[] = RESULT_PARAMS): Record<string, string> {
  const result: Record<string, string> = {};
  for (const key of keys) {
    const raw = params instanceof URLSearchParams ? params.get(key) : params[key];
    const value = Array.isArray(raw) ? raw[0] : raw;
    if (value != null && value.trim() !== "") result[key] = value.trim();
  }
  return result;
}

/** True when anything besides sorting narrows the results. */
export function hasFilters(params: Record<string, string>): boolean {
  return FILTER_PARAMS.some((key) => params[key]);
}

/** A search result in the shape the shared ad card renders. */
export function toAdCard(hit: SearchHit): AdCard & { distanceKm: number | null } {
  return {
    id: hit.id,
    slug: hit.slug,
    status: "ACTIVE",
    title: hit.title,
    price: hit.price,
    currency: hit.currency,
    negotiable: hit.negotiable,
    brand: hit.brand,
    model: hit.model,
    manufactureYear: hit.manufactureYear,
    mileageKm: hit.mileageKm,
    fuelType: hit.fuelType as AdCard["fuelType"],
    transmission: hit.transmission as AdCard["transmission"],
    condition: hit.condition as AdCard["condition"],
    city: hit.city,
    country: hit.country,
    coverImageUrl: hit.coverImageUrl,
    photoCount: hit.photoCount,
    likeCount: 0,
    likedByMe: null,
    storeId: hit.storeId,
    publishedAt: hit.publishedAt,
    distanceKm: hit.distanceKm,
    preOrder: hit.preOrder,
  };
}

const MONEY = new Intl.NumberFormat("en", { notation: "compact", maximumFractionDigits: 2 });
const title = (slug: string) => slug.split("-").filter(Boolean).map((word) => word[0].toUpperCase() + word.slice(1)).join(" ");
const enumLabel = (value: string) => title(value.toLowerCase().replaceAll("_", "-"));

/** A saved query string in words: "Toyota Aqua · Hybrid · Under 7M · Within 25 km of Kandy". */
export function describeQuery(queryString: string): string {
  const params = new URLSearchParams(queryString);
  const get = (key: string) => params.get(key) ?? undefined;
  const parts = [
    get("q") && `“${get("q")}”`,
    [get("brand"), get("model")].filter(Boolean).map((slug) => title(slug!)).join(" ") || undefined,
    get("category") && title(get("category")!),
    get("body") && title(get("body")!),
    get("fuel") && enumLabel(get("fuel")!),
    get("transmission") && enumLabel(get("transmission")!),
    get("condition") && enumLabel(get("condition")!),
    get("availability") && (get("availability")!.toLowerCase().startsWith("pre") ? "On pre-order" : "In stock"),
    get("priceMin") && `From ${MONEY.format(Number(get("priceMin")))}`,
    get("priceMax") && `Under ${MONEY.format(Number(get("priceMax")))}`,
    get("yearMin") && `${get("yearMin")} or newer`,
    get("yearMax") && `${get("yearMax")} or older`,
    get("mileageMax") && `Under ${Number(get("mileageMax")).toLocaleString("en")} km`,
    get("near") && `Within ${get("radiusKm") ?? 25} km of ${title(get("near")!)}`,
    get("lat") && `Within ${get("radiusKm") ?? 25} km of a saved location`,
    get("city") && `In ${get("city")}`,
  ];
  return parts.filter(Boolean).join(" · ") || "All vehicles";
}
