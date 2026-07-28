import type { PreorderRole, PreorderStatus } from "./types";

type BadgeVariant = "default" | "secondary" | "success" | "warning" | "destructive" | "outline";

export const PREORDER_STATUS: Record<PreorderStatus, { label: string; variant: BadgeVariant }> = {
  NEW: { label: "New", variant: "default" },
  CONTACTED: { label: "Contacted", variant: "warning" },
  ACCEPTED: { label: "Accepted", variant: "success" },
  REJECTED: { label: "Declined", variant: "destructive" },
  CANCELLED: { label: "Cancelled", variant: "secondary" },
};

const MOVE_LABELS: Record<PreorderStatus, string> = {
  NEW: "Reopen",
  CONTACTED: "Mark as contacted",
  ACCEPTED: "Accept",
  REJECTED: "Decline",
  CANCELLED: "Cancel reservation",
};

/** What the button that makes this move says. */
export const moveLabel = (next: PreorderStatus) => MOVE_LABELS[next];

/** Moves that close the reservation for good, so they ask first. */
export const isFinalMove = (next: PreorderStatus) => next === "REJECTED" || next === "CANCELLED";

/** Still being worked on: the buyer cannot reserve the same vehicle again until it closes. */
export const isOpen = (status: PreorderStatus) => status === "NEW" || status === "CONTACTED" || status === "ACCEPTED";

const HINTS: Record<PreorderRole, Record<PreorderStatus, string>> = {
  BUYER: {
    NEW: "Waiting for the seller to get in touch.",
    CONTACTED: "The seller has been in touch and will let you know.",
    ACCEPTED: "The seller is holding this vehicle for you.",
    REJECTED: "The seller can't hold this vehicle for you.",
    CANCELLED: "You cancelled this reservation.",
  },
  SELLER: {
    NEW: "Call the buyer, then mark it as contacted.",
    CONTACTED: "Accept to hold the vehicle for them, or decline.",
    ACCEPTED: "You're holding this vehicle for them.",
    REJECTED: "You declined this reservation.",
    CANCELLED: "The buyer cancelled this reservation.",
  },
};

/** One line on where things stand, from the viewer's side. */
export const statusHint = (status: PreorderStatus, role: PreorderRole) => HINTS[role][status];
