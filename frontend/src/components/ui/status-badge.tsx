import type { ReactNode } from "react";
import type { AdStatus } from "@/lib/listings/types";
import { cn } from "@/lib/utils";

/** What a status means to the reader, whatever it is the status of. */
export type StatusTone = "live" | "waiting" | "attention" | "stopped" | "sold" | "draft";

const TONES: Record<StatusTone, string> = {
  live: "bg-success/12 text-success",
  waiting: "bg-warning/15 text-foreground",
  attention: "bg-destructive/12 text-destructive",
  stopped: "bg-muted text-muted-foreground",
  // Sold looks the same everywhere: ink, the strongest neutral.
  sold: "bg-foreground text-background",
  draft: "border border-border-strong text-muted-foreground",
};

/** A small caps status label in one of the shared tones. */
export function StatusBadge({ tone, children, className }: { tone: StatusTone; children: ReactNode; className?: string }) {
  return (
    <span className={cn(
      "inline-flex h-[22px] w-fit shrink-0 items-center gap-1 whitespace-nowrap rounded-pill px-2 text-[0.66rem] font-bold tracking-[0.06em] uppercase [&_svg]:size-3",
      TONES[tone],
      className,
    )}>
      {children}
    </span>
  );
}

export const AD_STATUS: Record<AdStatus, { label: string; tone: StatusTone }> = {
  DRAFT: { label: "Draft", tone: "draft" },
  SUBMITTED: { label: "Submitted", tone: "waiting" },
  PAYMENT_REQUIRED: { label: "Needs a slot", tone: "waiting" },
  PENDING_REVIEW: { label: "In review", tone: "waiting" },
  ACTIVE: { label: "Live", tone: "live" },
  PAUSED: { label: "Paused", tone: "stopped" },
  SOLD: { label: "Sold", tone: "sold" },
  EXPIRED: { label: "Expired", tone: "stopped" },
  REJECTED: { label: "Rejected", tone: "attention" },
  REMOVED: { label: "Removed", tone: "attention" },
};

/** An ad's status, labelled and coloured the same on every page. */
export function AdStatusBadge({ status, className }: { status: AdStatus; className?: string }) {
  const { label, tone } = AD_STATUS[status];
  return <StatusBadge tone={tone} className={className}>{label}</StatusBadge>;
}
