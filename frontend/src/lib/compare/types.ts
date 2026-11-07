/** Comparing two vehicles listed on MarketWave (search-service). "left" and "right" are the page's order. */

import type { AdPriceInsight, SearchHit } from "@/lib/search/types";

export interface CompareFacts {
  id: string;
  slug: string;
  title: string;
  brand: string;
  model: string;
  categorySlug: string;
  categoryName: string | null;
  year: number;
  registrationYear: number | null;
  mileageKm: number | null;
  fuelType: string | null;
  transmission: string | null;
  condition: string | null;
  engineCc: number | null;
  bodyType: string | null;
  color: string | null;
  features: string[];
  price: number | null;
  currency: string | null;
  negotiable: boolean;
  city: string | null;
  /** Posted by a dealer's store; else a private seller. */
  dealer: boolean;
  coverImageUrl: string | null;
  photoCount: number;
  /** False once it's sold or removed. */
  live: boolean;
  publishedAt: string | null;
  availability: string | null;
  insight: AdPriceInsight | null;
}

export type Fact = "price" | "year" | "mileage" | "condition" | "features" | "engine";

/** What sets them apart: `better` is the side that wins (null when neither does, like engine size). */
export interface Difference {
  fact: Fact;
  better: "LEFT" | "RIGHT" | null;
  by: number | null;
  unit: string | null;
}

/** The AI's write-up, its sides as the page shows them ("first" is the left). */
export interface WriteUp {
  summary: string;
  firstPros: string[];
  firstCons: string[];
  firstGoodFor: string[];
  firstChecks: string[];
  secondPros: string[];
  secondCons: string[];
  secondGoodFor: string[];
  secondChecks: string[];
  generalKnowledge: string[];
  verdict: "FIRST" | "SECOND" | "DEPENDS";
  verdictReason: string | null;
}

/**
 * READY; GENERATING (ask again shortly); NONE or STALE (start it); FAILED (the last try didn't
 * work); NOT_FOR_SALE (one is sold: nothing to write); UNAVAILABLE (no AI model).
 */
export type WriteUpStatus = "READY" | "GENERATING" | "NONE" | "STALE" | "FAILED" | "NOT_FOR_SALE" | "UNAVAILABLE";

export interface WriteUpState {
  status: WriteUpStatus;
  content: WriteUp | null;
  model: string | null;
  writtenAt: string | null;
}

export interface Comparison {
  left: CompareFacts;
  right: CompareFacts;
  differences: Difference[];
  writeUp: WriteUpState;
  /** Live vehicles like the one no longer for sale. */
  alternatives: SearchHit[];
}

export interface PopularSide {
  slug: string;
  title: string;
  imageUrl: string | null;
  price: number | null;
  currency: string | null;
  year: number;
}

export interface PopularComparison {
  left: PopularSide;
  right: PopularSide;
  views: number;
}

export type ReportReason = "WRONG" | "MISLEADING" | "OFFENSIVE" | "OTHER";

/** A vehicle in the compare tray. */
export interface TrayItem {
  id: string;
  slug: string;
  title: string;
  imageUrl: string | null;
  price: number | null;
  currency: string | null;
}
