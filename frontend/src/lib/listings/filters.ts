/**
 * The /vehicles URL is the search state, so results are shareable, bookmarkable and
 * crawlable. URLs use readable values ("?category=suvs&brand=toyota&fuel=plugin-hybrid"),
 * which search-service accepts as they are.
 */
export type UrlParams = Record<string, string | string[] | undefined>;

export interface SortOption {
  value: string;
  label: string;
  /** Only offered when the search has keywords / a location. */
  needs?: "text" | "location";
}

export const SORTS: SortOption[] = [
  { value: "relevance", label: "Best match", needs: "text" },
  { value: "newest", label: "Newest first" },
  { value: "nearest", label: "Nearest first", needs: "location" },
  { value: "price-low", label: "Price: low to high" },
  { value: "price-high", label: "Price: high to low" },
  { value: "year-newest", label: "Year: newest first" },
  { value: "mileage-low", label: "Mileage: lowest first" },
];

/** The sort options that make sense for this search, and the one in effect. */
export function sortsFor(params: { q?: string; near?: string; lat?: string; sort?: string }): { options: SortOption[]; current: string } {
  const hasText = Boolean(params.q);
  const hasLocation = Boolean(params.near || params.lat);
  const options = SORTS.filter((sort) => !sort.needs || (sort.needs === "text" ? hasText : hasLocation));
  const requested = options.find((sort) => sort.value === params.sort)?.value;
  return { options, current: requested ?? (hasText ? "relevance" : "newest") };
}

/** PLUGIN_HYBRID <-> plugin-hybrid */
export const toUrlEnum = (value: string) => value.toLowerCase().replaceAll("_", "-");
export const fromUrlEnum = (value: string) => value.toUpperCase().replaceAll("-", "_");

export function first(params: UrlParams, key: string): string | undefined {
  const value = params[key];
  const text = Array.isArray(value) ? value[0] : value;
  return text?.trim() || undefined;
}

/** "kandy" -> "Kandy", "nuwara-eliya" -> "Nuwara Eliya" (for places named by slug in the URL). */
export function placeName(slug: string): string {
  return slug
    .split("-")
    .filter(Boolean)
    .map((word) => word[0].toUpperCase() + word.slice(1))
    .join(" ");
}

/** Human-readable heading for a search, e.g. "Toyota Aqua for sale near Kandy". */
export function resultsTitle(names: { brand?: string; model?: string; category?: string; city?: string; near?: string; aroundMe?: boolean }): string {
  const subject = [names.brand, names.model].filter(Boolean).join(" ") || names.category || "Vehicles";
  if (names.near) return `${subject} for sale near ${names.near}`;
  if (names.aroundMe) return `${subject} for sale near you`;
  if (names.city) return `${subject} for sale in ${names.city}`;
  return `${subject} for sale`;
}
