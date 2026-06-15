import type { AdFilters } from "./api";
import type { SortOrder, Taxonomy, VehicleModel } from "./types";

/**
 * The /vehicles URL is the filter state, so results are shareable, bookmarkable and
 * crawlable. URLs use readable slugs ("?category=suvs&brand=toyota&fuel=hybrid"); the API
 * takes numeric IDs and enum names, so this module translates between the two.
 */
export type UrlParams = Record<string, string | string[] | undefined>;

export const SORTS: { value: string; label: string; api: SortOrder }[] = [
  { value: "newest", label: "Newest first", api: "NEWEST" },
  { value: "price-low", label: "Price: low to high", api: "PRICE_LOW" },
  { value: "price-high", label: "Price: high to low", api: "PRICE_HIGH" },
  { value: "year-newest", label: "Year: newest first", api: "YEAR_NEWEST" },
];

/** PLUGIN_HYBRID <-> plugin-hybrid */
export const toUrlEnum = (value: string) => value.toLowerCase().replaceAll("_", "-");
export const fromUrlEnum = (value: string) => value.toUpperCase().replaceAll("-", "_");

export function first(params: UrlParams, key: string): string | undefined {
  const value = params[key];
  const text = Array.isArray(value) ? value[0] : value;
  return text?.trim() || undefined;
}

function positiveInt(text: string | undefined): number | undefined {
  if (!text) return undefined;
  const value = Number(text);
  return Number.isInteger(value) && value >= 0 ? value : undefined;
}

function option(text: string | undefined, allowed: { value: string }[]): string | undefined {
  if (!text) return undefined;
  const value = fromUrlEnum(text);
  return allowed.some((candidate) => candidate.value === value) ? value : undefined;
}

/** URL params -> API filters. Unknown slugs and malformed numbers are dropped, not errors. */
export function toApiFilters(params: UrlParams, taxonomy: Taxonomy, models: VehicleModel[] = []): AdFilters {
  const brand = taxonomy.brands.find((b) => b.slug === first(params, "brand"));
  const model = brand ? models.find((m) => m.brandId === brand.id && m.slug === first(params, "model")) : undefined;
  return {
    q: first(params, "q"),
    categoryId: taxonomy.categories.find((c) => c.slug === first(params, "category"))?.id,
    brandId: brand?.id,
    modelId: model?.id,
    bodyTypeId: taxonomy.bodyTypes.find((b) => b.slug === first(params, "body"))?.id,
    yearMin: positiveInt(first(params, "yearMin")),
    yearMax: positiveInt(first(params, "yearMax")),
    priceMin: positiveInt(first(params, "priceMin")),
    priceMax: positiveInt(first(params, "priceMax")),
    mileageMax: positiveInt(first(params, "mileageMax")),
    fuelType: option(first(params, "fuel"), taxonomy.fuelTypes),
    transmission: option(first(params, "transmission"), taxonomy.transmissions),
    condition: option(first(params, "condition"), taxonomy.conditions),
    city: first(params, "city"),
    sort: SORTS.find((s) => s.value === first(params, "sort"))?.api,
  };
}

/** The brand whose models must be loaded to resolve the "model" param. */
export function brandIdOf(params: UrlParams, taxonomy: Taxonomy): number | undefined {
  return taxonomy.brands.find((b) => b.slug === first(params, "brand"))?.id;
}

/** Human-readable heading for the current filters, e.g. "Toyota Aqua for sale". */
export function resultsTitle(params: UrlParams, taxonomy: Taxonomy, models: VehicleModel[] = []): string {
  const filters = toApiFilters(params, taxonomy, models);
  const brand = taxonomy.brands.find((b) => b.id === filters.brandId)?.name;
  const model = models.find((m) => m.id === filters.modelId)?.name;
  const category = taxonomy.categories.find((c) => c.id === filters.categoryId)?.name;
  const subject = [brand, model].filter(Boolean).join(" ") || category || "Vehicles";
  return filters.city ? `${subject} for sale in ${filters.city}` : `${subject} for sale`;
}
