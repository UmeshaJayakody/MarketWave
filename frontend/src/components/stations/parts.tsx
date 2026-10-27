import { DropletsIcon, PlugZapIcon, StarIcon, WrenchIcon, type LucideIcon } from "lucide-react";
import { StatusBadge, type StatusTone } from "@/components/ui/status-badge";
import { BOOKING_LABELS, STATUS_LABELS, TYPE_LABELS, formatRating } from "@/lib/stations/format";
import type { BookingStatus, StationStatus, StationType } from "@/lib/stations/types";
import { cn } from "@/lib/utils";

export const TYPE_ICONS: Record<StationType, LucideIcon> = { SERVICE: WrenchIcon, WASH: DropletsIcon, CHARGING: PlugZapIcon };

/** "Service · Wash · EV charging", each with its icon. */
export function StationTypes({ types, className }: { types: StationType[]; className?: string }) {
  const ordered = (["SERVICE", "WASH", "CHARGING"] as const).filter((type) => types.includes(type));
  return (
    <ul aria-label="Station types" className={cn("flex flex-wrap items-center gap-x-3 gap-y-1 text-xs font-medium text-muted-foreground", className)}>
      {ordered.map((type) => {
        const Icon = TYPE_ICONS[type];
        return (
          <li key={type} className="flex items-center gap-1">
            <Icon aria-hidden className="size-3.5 text-foreground" /> {TYPE_LABELS[type]}
          </li>
        );
      })}
    </ul>
  );
}

/** Five stars, filled to the rating (to the nearest half). Decorative: say the number in text next to it. */
export function Stars({ value, className }: { value: number; className?: string }) {
  const halves = Math.round(value * 2);
  return (
    <span aria-hidden className={cn("inline-flex items-center gap-0.5", className)}>
      {[1, 2, 3, 4, 5].map((star) => {
        const fill = halves >= star * 2 ? "full" : halves === star * 2 - 1 ? "half" : "none";
        return (
          <span key={star} className="relative inline-flex size-3.5">
            <StarIcon className="absolute inset-0 size-3.5 text-border-strong" />
            {fill !== "none" && (
              <span className={cn("absolute inset-y-0 left-0 overflow-hidden", fill === "half" ? "w-1/2" : "w-full")}>
                <StarIcon className="size-3.5 fill-brand text-brand" />
              </span>
            )}
          </span>
        );
      })}
    </span>
  );
}

/** "★★★★☆ 4.3 (12)", or "No reviews yet". */
export function RatingLine({ average, count, className }: { average: number | null; count: number; className?: string }) {
  const rating = formatRating(average);
  if (!rating || count === 0) return <span className={cn("text-xs text-muted-foreground", className)}>No reviews yet</span>;
  return (
    <span className={cn("inline-flex items-center gap-1.5 text-xs", className)}>
      <Stars value={average ?? 0} />
      <span className="font-semibold tabular-nums">{rating}</span>
      <span className="text-muted-foreground tabular-nums">({count} {count === 1 ? "review" : "reviews"})</span>
    </span>
  );
}

const STATION_TONES: Record<StationStatus, StatusTone> = { PENDING: "waiting", APPROVED: "live", REJECTED: "attention", SUSPENDED: "stopped" };

export function StationStatusBadge({ status }: { status: StationStatus }) {
  return <StatusBadge tone={STATION_TONES[status]}>{STATUS_LABELS[status]}</StatusBadge>;
}

const BOOKING_TONES: Record<BookingStatus, StatusTone> = { REQUESTED: "waiting", ACCEPTED: "live", DECLINED: "attention", CANCELLED: "stopped" };

export function BookingStatusBadge({ status, owner }: { status: BookingStatus; owner?: boolean }) {
  return <StatusBadge tone={BOOKING_TONES[status]}>{owner && status === "REQUESTED" ? "New request" : BOOKING_LABELS[status]}</StatusBadge>;
}
