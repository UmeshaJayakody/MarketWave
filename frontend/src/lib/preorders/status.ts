import type { PreorderRole, PreorderStatus, Registration } from "./types";

type BadgeVariant = "default" | "secondary" | "success" | "warning" | "destructive" | "outline";

export const PREORDER_STATUS: Record<PreorderStatus, { label: string; variant: BadgeVariant }> = {
  ACTIVE: { label: "Waiting", variant: "default" },
  COMPLETED: { label: "Completed", variant: "success" },
  CANCELLED: { label: "Cancelled", variant: "secondary" },
  REMOVED: { label: "Removed", variant: "destructive" },
};

/** Still waiting for the vehicle: the buyer can't register for it again, and can cancel. */
export const isActive = (status: PreorderStatus) => status === "ACTIVE";

/** Takes one of the ad's places. */
export const holdsPlace = (status: PreorderStatus) => status === "ACTIVE" || status === "COMPLETED";

/** How far along this person is, 0 to 100, for a progress bar. */
export function progress(registration: Pick<Registration, "stageIndex" | "stageCount" | "status">): number {
  if (registration.status === "COMPLETED") return 100;
  if (registration.stageCount <= 1) return 0;
  return Math.round((registration.stageIndex / (registration.stageCount - 1)) * 100);
}

/** One line on where things stand, from the viewer's side. */
export function statusHint(registration: Pick<Registration, "status" | "stageLabel">, role: PreorderRole): string {
  switch (registration.status) {
    case "ACTIVE":
      return role === "BUYER" ? `Now: ${registration.stageLabel}. The dealer updates this as your vehicle moves.`
        : `At ${registration.stageLabel}. Move them on as the vehicle does.`;
    case "COMPLETED":
      return role === "BUYER" ? "Complete. Enjoy your vehicle." : "Complete: handed over.";
    case "CANCELLED":
      return role === "BUYER" ? "You cancelled this pre-order." : "The buyer cancelled this pre-order.";
    case "REMOVED":
      return role === "BUYER" ? "The dealer removed this pre-order." : "You removed this registration.";
  }
}
