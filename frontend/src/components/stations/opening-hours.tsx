"use client";

import { ClockIcon } from "lucide-react";
import { useEffect, useState } from "react";
import { DAYS, DAY_LABELS, colomboClock, formatClock, openingStatus } from "@/lib/stations/format";
import type { Day, Hours } from "@/lib/stations/types";
import { cn } from "@/lib/utils";

/** The clock, read in the browser and once a minute after (never while rendering on the server). */
function useNow(): Date | null {
  const [now, setNow] = useState<Date | null>(null);
  useEffect(() => {
    const tick = () => setNow(new Date());
    tick();
    const timer = setInterval(tick, 60_000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

/** "Open · closes 5:00 PM" in green, or when it opens next. */
export function OpenNow({ hours, className }: { hours: Hours[]; className?: string }) {
  const now = useNow();
  const status = now ? openingStatus(hours, now) : null;
  if (!status) return <span className={cn("text-sm text-muted-foreground", className)}>{hours.length === 0 ? "Hours not listed" : " "}</span>;
  return (
    <span className={cn("inline-flex items-center gap-1.5 text-sm font-medium", status.open ? "text-success" : "text-muted-foreground", className)}>
      <ClockIcon aria-hidden className="size-4" /> {status.text}
    </span>
  );
}

/** The week's hours, today marked. */
export function HoursTable({ hours }: { hours: Hours[] }) {
  const now = useNow();
  const today: Day | null = now ? colomboClock(now).day : null;
  const byDay = new Map(hours.map((entry) => [entry.day, entry]));
  return (
    <dl className="flex flex-col text-sm">
      {DAYS.map((day) => {
        const entry = byDay.get(day);
        return (
          <div key={day} aria-current={day === today ? "date" : undefined}
            className="flex justify-between gap-4 border-b py-2 last:border-b-0 aria-[current=date]:font-semibold">
            <dt>{DAY_LABELS[day]}{day === today && <span className="sr-only"> (today)</span>}</dt>
            <dd className={cn("tabular-nums", !entry && "text-muted-foreground")}>
              {entry ? `${formatClock(entry.opens)} – ${formatClock(entry.closes)}` : "Closed"}
            </dd>
          </div>
        );
      })}
    </dl>
  );
}
