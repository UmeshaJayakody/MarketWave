/** Reviews & guides: articles MarketWave staff write (site-service, /api/v1/blog/guides). */
export type GuideCategory = "REVIEW" | "BUYING_GUIDE" | "MAINTENANCE" | "SAFETY" | "NEWS";

export type GuideSummary = {
  slug: string;
  title: string;
  excerpt: string | null;
  coverUrl: string | null;
  category: GuideCategory;
  brandSlug: string | null;
  modelSlug: string | null;
  byline: string;
  readingMinutes: number;
  featured: boolean;
  publishedAt: string;
};

export type GuideView = GuideSummary & {
  id: string;
  body: string;
  status: "DRAFT" | "PUBLISHED";
  updatedAt: string;
  version: number;
};

export type GuidePage = {
  items: GuideSummary[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
};

/** The categories in menu order, with the address each uses (?category=reviews). */
export const GUIDE_CATEGORIES: { value: GuideCategory; slug: string; label: string }[] = [
  { value: "REVIEW", slug: "reviews", label: "Reviews" },
  { value: "BUYING_GUIDE", slug: "buying", label: "Buying guides" },
  { value: "MAINTENANCE", slug: "maintenance", label: "Maintenance" },
  { value: "SAFETY", slug: "safety", label: "Safety" },
  { value: "NEWS", slug: "news", label: "News" },
];

export const categoryLabel = (value: GuideCategory) =>
  GUIDE_CATEGORIES.find((category) => category.value === value)?.label ?? "Guide";

export const categoryFromSlug = (slug: string | undefined) =>
  GUIDE_CATEGORIES.find((category) => category.slug === slug);
