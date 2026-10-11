"use client";

import { createContext, useContext, type ReactNode } from "react";
import { featureOn, MARKETPLACE_PATHS, sitePaths, type Paths } from "./customer-paths";
import type { AccountsSettings, SiteFeature } from "./types";

/** The dealer site a customer is on, for the components MarketWave and dealer sites share. */
export interface CustomerSite {
  handle: string;
  name: string;
  /** The store's country: the default for a new customer's account. */
  country: string;
  logoUrl: string | null;
  coverUrl: string | null;
  /** The page listing the stock. */
  stockPath: string;
  /**
   * On the dealer's own address. On the path fallback (MarketWave's address, and its session)
   * customers are sent to `url` to sign in.
   */
  here: boolean;
  /** The dealer's own address. */
  url: string;
  features: Partial<Record<SiteFeature, boolean>>;
  accounts: AccountsSettings;
}

const Context = createContext<CustomerSite | null>(null);

export function CustomerSiteProvider({ site, children }: { site: CustomerSite; children: ReactNode }) {
  return <Context.Provider value={site}>{children}</Context.Provider>;
}

/** The dealer site, or null on MarketWave. */
export function useCustomerSite(): CustomerSite | null {
  return useContext(Context);
}

/** Paths for this site's customer, or MarketWave's. */
export function usePaths(): Paths {
  const site = useCustomerSite();
  return site ? sitePaths(site.stockPath) : MARKETPLACE_PATHS;
}

/** A feature that's on here: always on MarketWave, as the dealer set it on their site. */
export function useFeature(feature: SiteFeature): boolean {
  const site = useCustomerSite();
  return site ? featureOn(site, feature) : true;
}
