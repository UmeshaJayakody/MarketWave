"use client";

import { LogoLoader } from "@/components/layout/logo-loader";
import { AvailabilityCalendar } from "@/components/rentals/availability-calendar";
import { errorMessage } from "@/lib/api/problem";
import { addDays } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { useBusBusy } from "@/lib/trips/hooks";

/** The days a bus is booked for trips, a month at a time, for anyone to see before asking. */
export function BusAvailability({ busId }: { busId: string }) {
  const today = useToday();
  const lastDay = today ? addDays(today, 365) : "";
  const busy = useBusBusy(busId, today ?? "", lastDay, Boolean(today));
  if (!today || busy.isPending) return <LogoLoader size="section" className="h-72 max-w-md" />;
  if (busy.isError) return <p className="text-sm text-destructive">{errorMessage(busy.error)}</p>;
  return (
    <div className="max-w-md">
      <AvailabilityCalendar today={today} lastDay={lastDay} busy={busy.data} />
    </div>
  );
}
