import type { AdStatus } from "./types";

export type AdAction = "edit" | "submit" | "withdraw" | "pause" | "reactivate" | "markSold" | "remove";

/**
 * Which buttons to offer for an ad in each state. Mirrors AdStatus.TRANSITIONS in
 * listing-service, which remains the authority: a stale page gets a 409/422 from the API.
 */
const ACTIONS: Record<AdStatus, AdAction[]> = {
  DRAFT: ["edit", "submit", "remove"],
  SUBMITTED: ["withdraw", "remove"],
  PAYMENT_REQUIRED: ["edit", "submit", "withdraw", "remove"],
  PENDING_REVIEW: ["edit", "withdraw", "remove"],
  ACTIVE: ["edit", "pause", "markSold", "remove"],
  PAUSED: ["edit", "reactivate", "markSold", "remove"],
  SOLD: ["remove"],
  // Submitting an expired ad renews it: same content, new listing period.
  EXPIRED: ["submit", "remove"],
  REJECTED: ["edit", "submit", "withdraw", "remove"],
  REMOVED: [],
};

export const actionsFor = (status: AdStatus): AdAction[] => ACTIONS[status];
export const can = (status: AdStatus, action: AdAction) => ACTIONS[status].includes(action);

/** One line telling the seller what happens next. */
export const STATUS_HINTS: Record<AdStatus, string> = {
  DRAFT: "Only you can see this ad until you submit it for review.",
  SUBMITTED: "Reserving an ad slot.",
  PAYMENT_REQUIRED: "You've used your free ads. Buy a slot to publish it.",
  PENDING_REVIEW: "A moderator will review it shortly.",
  ACTIVE: "Live and visible to buyers.",
  PAUSED: "Hidden from buyers until you reactivate it.",
  SOLD: "Marked as sold. Buyers can still see it.",
  EXPIRED: "The listing period ended. Renew it to publish it again.",
  REJECTED: "Not approved. Fix the issue below and submit again.",
  REMOVED: "Removed.",
};

/** Seller-facing wording for automatic moderation findings. */
export const FLAG_LABELS: Record<string, string> = {
  PROHIBITED_CONTENT: "Contains words or items we don't allow",
  CONTACT_DETAILS_IN_TEXT: "Phone numbers, emails or links in the title or description",
  PRICE_TOO_LOW: "The price is unusually low for this vehicle",
  POSSIBLE_DUPLICATE: "Very similar to another of your ads",
  NEW_SELLER: "First ads from new sellers are checked by our team",
  AI_SCAM_SIGNAL: "Our automatic scam check asked a person to take a look",
};

/** Tabs on the My Ads page: every state a seller's ad can be in has one. */
export const STATUS_TABS: { label: string; status?: AdStatus }[] = [
  { label: "All" },
  { label: "Live", status: "ACTIVE" },
  { label: "In review", status: "PENDING_REVIEW" },
  { label: "Needs a slot", status: "PAYMENT_REQUIRED" },
  { label: "Submitted", status: "SUBMITTED" },
  { label: "Drafts", status: "DRAFT" },
  { label: "Paused", status: "PAUSED" },
  { label: "Rejected", status: "REJECTED" },
  { label: "Sold", status: "SOLD" },
  { label: "Expired", status: "EXPIRED" },
];
