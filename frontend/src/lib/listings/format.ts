import type { AdStatus, Condition, FuelType, Transmission } from "./types";

const priceFormats = new Map<string, Intl.NumberFormat>();

/** "Rs 6,750,000" / "$25,000" without decimals; vehicle prices are whole numbers. */
export function formatPrice(amount: number, currency: string): string {
  let format = priceFormats.get(currency);
  if (!format) {
    format = new Intl.NumberFormat(currency === "LKR" ? "en-LK" : "en", {
      style: "currency",
      currency,
      maximumFractionDigits: 0,
      currencyDisplay: currency === "LKR" ? "narrowSymbol" : "symbol",
    });
    priceFormats.set(currency, format);
  }
  return format.format(amount);
}

/** Compact form for cards: "Rs 6.75M". */
export function formatPriceShort(amount: number, currency: string): string {
  return new Intl.NumberFormat(currency === "LKR" ? "en-LK" : "en", {
    style: "currency",
    currency,
    notation: "compact",
    maximumFractionDigits: 2,
    currencyDisplay: currency === "LKR" ? "narrowSymbol" : "symbol",
  }).format(amount);
}

/** "Similar ones are listed for Rs 6.5M to Rs 6.9M", or one figure when the range rounds to it. */
export function listedFor(low: number, high: number, currency: string): string {
  const from = formatPriceShort(low, currency);
  const to = formatPriceShort(high, currency);
  return from === to ? `Similar ones are listed for about ${from}` : `Similar ones are listed for ${from} to ${to}`;
}

export function formatMileage(km: number | null | undefined): string | null {
  return km == null ? null : `${new Intl.NumberFormat("en").format(km)} km`;
}

const LABELS: Record<string, string> = {
  PETROL: "Petrol", DIESEL: "Diesel", HYBRID: "Hybrid", PLUGIN_HYBRID: "Plug-in hybrid", ELECTRIC: "Electric",
  CNG: "CNG", LPG: "LPG", MANUAL: "Manual", AUTOMATIC: "Automatic", TIPTRONIC: "Tiptronic", CVT: "CVT",
  BRAND_NEW: "Brand new", RECONDITIONED: "Reconditioned", USED: "Used",
};

export const label = (value: FuelType | Transmission | Condition | string | null | undefined) =>
  value ? (LABELS[value] ?? value) : null;

export const STATUS_LABELS: Record<AdStatus, string> = {
  DRAFT: "Draft",
  SUBMITTED: "Submitted",
  PAYMENT_REQUIRED: "Needs a slot",
  PENDING_REVIEW: "In review",
  ACTIVE: "Live",
  PAUSED: "Paused",
  SOLD: "Sold",
  EXPIRED: "Expired",
  REJECTED: "Rejected",
  REMOVED: "Removed",
};

export const STATUS_VARIANTS: Record<AdStatus, "default" | "secondary" | "success" | "warning" | "destructive" | "outline"> = {
  DRAFT: "outline",
  SUBMITTED: "secondary",
  PAYMENT_REQUIRED: "warning",
  PENDING_REVIEW: "warning",
  ACTIVE: "success",
  PAUSED: "secondary",
  SOLD: "default",
  EXPIRED: "secondary",
  REJECTED: "destructive",
  REMOVED: "destructive",
};

const relative = new Intl.RelativeTimeFormat("en", { numeric: "auto" });

/** "3 days ago", "yesterday". */
export function timeAgo(iso: string | null | undefined, now = Date.now()): string | null {
  if (!iso) return null;
  const seconds = Math.round((Date.parse(iso) - now) / 1000);
  const units: [Intl.RelativeTimeFormatUnit, number][] = [
    ["year", 31_536_000], ["month", 2_592_000], ["week", 604_800], ["day", 86_400], ["hour", 3_600], ["minute", 60],
  ];
  for (const [unit, size] of units) {
    if (Math.abs(seconds) >= size) return relative.format(Math.round(seconds / size), unit);
  }
  return "just now";
}

const CALLING_CODES: Record<string, string> = { LK: "94", IN: "91", AE: "971", AU: "61", GB: "44", US: "1" };

/** International digits for wa.me: "077 123 4567" in Sri Lanka becomes "94771234567". */
export function whatsappNumber(phone: string, country: string): string {
  const digits = phone.replace(/[^\d+]/g, "");
  if (digits.startsWith("+")) return digits.slice(1);
  if (digits.startsWith("00")) return digits.slice(2);
  const code = CALLING_CODES[country];
  return code && digits.startsWith("0") ? code + digits.slice(1) : digits;
}
