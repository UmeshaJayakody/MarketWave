import type { AdCard, PreOrderSummary } from "@/lib/listings/types";

const MONTHS = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"];

/** "2027-03" -> "Mar 2027". Parsed by hand, so the server and the browser always agree. */
export function arrivalLabel(month: string | null | undefined): string | null {
  const match = month ? /^(\d{4})-(\d{2})/.exec(month) : null;
  if (!match) return null;
  return `${MONTHS[Number(match[2]) - 1]} ${match[1]}`;
}

/** Where pre-orders usually come from; anything else by its code. */
const ORIGINS: Record<string, string> = {
  JP: "Japan", IN: "India", CN: "China", TH: "Thailand", KR: "South Korea", MY: "Malaysia", ID: "Indonesia",
  SG: "Singapore", AE: "United Arab Emirates", GB: "United Kingdom", DE: "Germany", FR: "France", IT: "Italy",
  SE: "Sweden", US: "United States", AU: "Australia", PK: "Pakistan", BD: "Bangladesh", TR: "Turkey",
};

export const ORIGIN_OPTIONS = Object.entries(ORIGINS).map(([code, name]) => ({ code, name }))
  .sort((a, b) => a.name.localeCompare(b.name));

export function originName(code: string | null | undefined): string | null {
  if (!code) return null;
  return ORIGINS[code] ?? code;
}

/** A card's pre-order, whichever service it came from. */
export function preOrderOf(ad: AdCard): PreOrderSummary | null {
  if (ad.preOrder) return ad.preOrder;
  if (ad.availability?.type === "PRE_ORDER") {
    return { expectedArrival: ad.availability.expectedArrival, originCountry: ad.availability.originCountry,
      places: null, registered: null, open: null };
  }
  return null;
}

/** "3 places left", "Registration closed" or "Full"; null while the places aren't known. */
export function placesLabel(preOrder: { places: number | null; registered: number | null; open: boolean | null }): string | null {
  if (preOrder.places == null || preOrder.registered == null) return null;
  if (preOrder.registered >= preOrder.places) return "Full";
  if (preOrder.open === false) return "Registration closed";
  const left = preOrder.places - preOrder.registered;
  return `${left} ${left === 1 ? "place" : "places"} left`;
}

/** Whether a buyer can still register, as far as the card knows. */
export function takingRegistrations(preOrder: PreOrderSummary): boolean {
  return placesLabel(preOrder)?.endsWith("left") ?? true;
}
