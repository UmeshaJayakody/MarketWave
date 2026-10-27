import type { AvailabilityType, PreOrderSummary } from "@/lib/listings/types";

/** Mirrors search-service's views (SearchViews, Facets, SearchHit). */

export interface SearchHit {
  id: string;
  slug: string;
  title: string;
  price: number;
  currency: string;
  negotiable: boolean;
  brand: string;
  model: string;
  manufactureYear: number;
  mileageKm: number | null;
  fuelType: string | null;
  transmission: string | null;
  condition: string;
  city: string;
  country: string;
  latitude: number | null;
  longitude: number | null;
  coverImageUrl: string | null;
  photoCount: number;
  storeId: string | null;
  publishedAt: string | null;
  distanceKm: number | null;
  availability: AvailabilityType;
  /** Set for a pre-order. */
  preOrder: PreOrderSummary | null;
}

/**
 * EXACT: the keywords matched. FUZZY: close spellings did. SEMANTIC: ranked by meaning as well,
 * so ads can match without the words. RELAXED: a typed sentence's leftover words matched
 * nothing, so the results are its filters alone.
 */
export type MatchMode = "EXACT" | "FUZZY" | "SEMANTIC" | "RELAXED";

/** How an ad's asking price compares with similar live ads (search-service's AdPriceInsight). */
export interface AdPriceInsight {
  estimate: { estimate: number; low: number; high: number; currency: string; comparables: number; basis: string; confidence: string };
  price: number;
  differencePercent: number;
  verdict: "BELOW" | "FAIR" | "ABOVE";
}

/** One month of a spec's market: every such ad live that month, at the last price it asked. */
export interface PriceHistoryMonth {
  /** "2026-10" */
  month: string;
  average: number;
  /** The middle half of asking prices: 25th to 75th percentile. */
  low: number;
  high: number;
  ads: number;
}

/**
 * How the asking price of an ad's spec (make, model and year, fuel and gearbox) moved, from the
 * first such ad on MarketWave to now (search-service's PriceHistories.History).
 */
export interface PriceHistory {
  adId: string;
  /** "2023 Genesis GV70" */
  vehicle: string;
  brandName: string;
  modelName: string;
  year: number;
  fuelType: string | null;
  transmission: string | null;
  currency: string;
  adPrice: number;
  adLive: boolean;
  /** Oldest first; months without any such ad live are left out. */
  months: PriceHistoryMonth[];
}

/** A typed sentence read as /vehicles filters (search-service's UnderstandView). */
export interface Understanding {
  filters: Record<string, string>;
  understood: { phrase: string; label: string; keys: string[] }[];
  keywords: string | null;
  /** RULES, or AI when a language model added something. */
  source: "RULES" | "AI";
  /** The /vehicles parameters that apply it. */
  queryString: string;
}

export interface SearchResult {
  items: SearchHit[];
  nextCursor: string | null;
  sort: string;
  match: MatchMode;
}

export interface FacetValue {
  value: string;
  label: string | null;
  count: number;
}

export interface Facets {
  total: number;
  category: FacetValue[];
  brand: FacetValue[];
  model: FacetValue[];
  bodyType: FacetValue[];
  fuelType: FacetValue[];
  transmission: FacetValue[];
  condition: FacetValue[];
}

export interface Suggestion {
  label: string;
  brand: string;
  model: string | null;
  count: number;
}

export interface SearchStats {
  total: number;
  categories: FacetValue[];
  brands: FacetValue[];
}

export interface City {
  slug: string;
  name: string;
  district: string | null;
  country: string;
  latitude: number;
  longitude: number;
}

export interface SavedSearch {
  id: string;
  name: string;
  queryString: string;
  alertsEnabled: boolean;
  matchCount: number;
  lastMatchedAt: string | null;
  createdAt: string;
}
