"use client";

import { LogoLoader } from "@/components/layout/logo-loader";
import { errorMessage } from "@/lib/api/problem";
import { addDays } from "@/lib/rentals/format";
import { useBusyDays, useToday } from "@/lib/rentals/hooks";
import { AvailabilityCalendar } from "./availability-calendar";

/** The vehicle's taken days, a month at a time, for anyone to see before asking. */
export function AvailabilityPreview({ vehicleId }: { vehicleId: string }) {
  const today = useToday();
  const lastDay = today ? addDays(today, 180) : "";
  const busy = useBusyDays(vehicleId, today ?? "", lastDay, Boolean(today));
  if (!today || busy.isPending) return <LogoLoader size="section" className="h-72 max-w-md" />;
  if (busy.isError) return <p className="text-sm text-destructive">{errorMessage(busy.error)}</p>;
  return (
    <div className="max-w-md">
      <AvailabilityCalendar today={today} lastDay={lastDay} busy={busy.data} />
    </div>
  );
}
