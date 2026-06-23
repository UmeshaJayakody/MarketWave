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
}

export type MatchMode = "EXACT" | "FUZZY";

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
