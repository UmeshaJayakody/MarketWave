/** Mirrors search-service's WantedService views. */
export interface WantedRequest {
  id: string;
  title: string;
  description: string | null;
  /** "Nimal P.": never the buyer's full name. */
  buyerName: string;
  /** The criteria as /vehicles parameters. */
  queryString: string;
  budget: number | null;
  placeName: string | null;
  radiusKm: number | null;
  open: boolean;
  matchCount: number;
  createdAt: string;
  expiresAt: string;
  mine: boolean;
}

export interface WantedMatch {
  adId: string;
  slug: string;
  title: string;
  price: number;
  currency: string;
  city: string | null;
  coverImageUrl: string | null;
  live: boolean;
  /** Offered by its seller (with an optional message), rather than found when it was listed. */
  offered: boolean;
  message: string | null;
  matchedAt: string;
}
