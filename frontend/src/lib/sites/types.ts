/** Mirrors site-service: the site document (SiteDocumentValidator) and the store/site/blog views. */

export type BlockType =
  | "HERO" | "INVENTORY" | "FEATURED" | "RICH_TEXT" | "GALLERY" | "TESTIMONIALS" | "CONTACT" | "HOURS" | "TEAM"
  | "FAQ" | "CTA" | "STATS" | "BRANDS" | "FINANCE_CALCULATOR" | "BLOG_POSTS";

export type Props = Record<string, unknown>;

export interface Block {
  id: string;
  type: BlockType;
  props: Props;
}

export interface Page {
  slug: string;
  title: string;
  showInNav: boolean;
  seo: { title?: string; description?: string };
  blocks: Block[];
}

export type ThemeFont = "hanken" | "inter" | "poppins" | "montserrat" | "playfair";
export type ThemeRadius = "none" | "sm" | "md" | "lg" | "full";

export interface Theme {
  primary: string;
  accent: string;
  mode: "light" | "dark";
  font: ThemeFont;
  radius: ThemeRadius;
}

/** What a dealer can switch on or off on their site; each is on unless set to false. */
export type SiteFeature = "accounts" | "preorders" | "chat" | "saved" | "notifications" | "prices" | "whatsapp" | "phone";

/** A sign-in or sign-up page's photo and words, set in the editor. */
export interface AuthPageSettings {
  image?: string;
  headline?: string;
  text?: string;
}

export interface AccountsSettings {
  signIn?: AuthPageSettings;
  signUp?: AuthPageSettings;
  /** The top of the customer's account pages. */
  area?: { welcome?: string; text?: string; image?: string };
}

export interface SiteDocument {
  schemaVersion: 1;
  theme: Theme;
  pages: Page[];
  footer: { text?: string };
  features?: Partial<Record<SiteFeature, boolean>>;
  accounts?: AccountsSettings;
  emails?: { signOff?: string };
}

export interface OpeningHours {
  day: "MON" | "TUE" | "WED" | "THU" | "FRI" | "SAT" | "SUN";
  open: string;
  close: string;
}

export interface Social {
  facebook: string | null;
  instagram: string | null;
  youtube: string | null;
  tiktok: string | null;
}

export interface PublicStore {
  id: string;
  handle: string;
  name: string;
  tagline: string | null;
  description: string | null;
  logoUrl: string | null;
  coverUrl: string | null;
  phone: string | null;
  whatsapp: string | null;
  email: string | null;
  address: string | null;
  city: string | null;
  country: string;
  latitude: number | null;
  longitude: number | null;
  openingHours: OpeningHours[];
  social: Social;
}

export interface PublishedSite {
  store: PublicStore;
  document: SiteDocument | null;
  version: number | null;
  publishedAt: string | null;
}

export type StoreRole = "OWNER" | "MANAGER" | "EDITOR";

export interface StoreDetails {
  store: PublicStore;
  role: StoreRole;
  status: "ACTIVE" | "SUSPENDED";
  published: boolean;
  publishedAt: string | null;
}

export interface MyStore {
  id: string;
  handle: string;
  name: string;
  logoUrl: string | null;
  role: StoreRole;
  published: boolean;
  publishedAt: string | null;
}

export interface StoreCard {
  id: string;
  handle: string;
  name: string;
  tagline: string | null;
  logoUrl: string | null;
  coverUrl: string | null;
  city: string | null;
  country: string;
}

export interface HandleCheck {
  handle: string;
  available: boolean;
  reason: string | null;
}

export interface DraftView {
  storeId: string;
  handle: string;
  document: SiteDocument;
  version: number;
  publishedVersion: number | null;
  publishedAt: string | null;
}

export interface VersionView {
  id: string;
  number: number;
  note: string | null;
  publishedAt: string;
  publishedBy: string;
  live: boolean;
}

export interface TemplateView {
  id: string;
  name: string;
  description: string;
  primary: string;
  accent: string;
  mode: "light" | "dark";
  font: ThemeFont;
}

export interface BlogPostView {
  id: string;
  slug: string;
  title: string;
  excerpt: string | null;
  body: string;
  coverUrl: string | null;
  status: "DRAFT" | "PUBLISHED";
  publishedAt: string | null;
  updatedAt: string;
  version: number;
}

export interface BlogPostSummary {
  slug: string;
  title: string;
  excerpt: string | null;
  coverUrl: string | null;
  publishedAt: string | null;
}

export interface UploadTicket {
  uploadUrl: string;
  headers: Record<string, string>;
  publicUrl: string;
  expiresAt: string;
}
