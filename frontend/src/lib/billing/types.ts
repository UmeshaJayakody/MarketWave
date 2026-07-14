export type SlotPack = "SLOTS_1" | "SLOTS_5" | "SLOTS_10";

export interface PackPrice {
  pack: SlotPack;
  quantity: number;
  discountPercent: number;
  price: number;
}

/** One category's terms this month; categoryId null is the country's default. */
export interface Terms {
  categoryId: number | null;
  freeAdsPerMonth: number;
  slotPrice: number;
  currency: string;
  packs: PackPrice[];
}

export interface PriceList {
  country: string;
  month: string;
  defaults: Terms;
  categories: Terms[];
}

export interface CategoryEntitlement {
  categoryId: number;
  freeAdsPerMonth: number;
  freeUsed: number;
  credits: number;
  slotPrice: number;
  currency: string;
  /** Ads waiting for a paid slot. */
  waitingAds: string[];
}

export interface Entitlements {
  country: string;
  month: string;
  defaults: Terms;
  categories: CategoryEntitlement[];
}

export type PaymentStatus = "PENDING" | "SUCCEEDED" | "FAILED" | "CANCELLED";

export interface Payment {
  id: string;
  categoryId: number;
  product: SlotPack;
  quantity: number;
  amount: number;
  currency: string;
  gateway: string;
  status: PaymentStatus;
  failureReason: string | null;
  createdAt: string;
  completedAt: string | null;
}

/** An HTML form the browser submits to start paying. */
export interface Checkout {
  method: "GET" | "POST";
  actionUrl: string;
  fields: Record<string, string>;
}

export interface PricingRule {
  id: string;
  country: string;
  categoryId: number | null;
  effectiveFrom: string;
  freeAdsPerMonth: number;
  slotPrice: number;
  currency: string;
}
