import type { SiteDocument, SiteFeature } from "./types";

/** Request header naming the dealer site an API call comes from; set only by proxy.ts. */
export const SITE_HEADER = "X-MarketWave-Site";

/** A dealer site's customer pages, which only work on the dealer's own address. */
export const CUSTOMER_PATHS = ["/login", "/register", "/forgot-password", "/reset-password", "/verify-email", "/account"];

/** Whether a feature is on: each is, unless the dealer switched it off in the editor. */
export function featureOn(document: Pick<SiteDocument, "features"> | null | undefined, feature: SiteFeature): boolean {
  return document?.features?.[feature] !== false;
}

/**
 * Where a page lives. The dealer's customers have their pre-orders and messages under /account,
 * and the dealer's vehicles at /vehicles; MarketWave keeps its own paths.
 */
export interface Paths {
  ad: (slug: string) => string;
  preorder: (id: string) => string;
  preorders: string;
  conversation: (id: string) => string;
  messages: string;
  /** Where to look for vehicles. */
  browse: string;
  /** Where to look for vehicles on pre-order. */
  browsePreorders: string;
}

export const MARKETPLACE_PATHS: Paths = {
  ad: (slug) => `/ads/${slug}`,
  preorder: (id) => `/preorders/${id}`,
  preorders: "/account/preorders",
  conversation: (id) => `/messages/${id}`,
  messages: "/messages",
  browse: "/vehicles",
  browsePreorders: "/vehicles?availability=pre-order",
};

export function sitePaths(stockPath: string): Paths {
  return {
    ad: (slug) => `/vehicles/${slug}`,
    preorder: (id) => `/account/preorders/${id}`,
    preorders: "/account/preorders",
    conversation: (id) => `/account/messages/${id}`,
    messages: "/account/messages",
    browse: stockPath,
    browsePreorders: stockPath,
  };
}
