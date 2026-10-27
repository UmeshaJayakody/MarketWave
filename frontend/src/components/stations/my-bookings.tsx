"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon } from "lucide-react";
import Link from "next/link";
import { useEffect, useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { stationsApi } from "@/lib/stations/api";
import { formatBookingTime } from "@/lib/stations/format";
import { stationKeys, useMyBookings } from "@/lib/stations/hooks";
import type { Booking } from "@/lib/stations/types";
import { BookingStatusBadge } from "./parts";

/** The time, read in the browser (never while rendering on the server). */
function useNowMs(): number | null {
  const [now, setNow] = useState<number | null>(null);
  useEffect(() => {
    const tick = () => setNow(Date.now());
    tick();
    const timer = setInterval(tick, 60_000);
    return () => clearInterval(timer);
  }, []);
  return now;
}

function Row({ booking, now }: { booking: Booking; now: number | null }) {
  const queryClient = useQueryClient();
  const upcoming = now != null && Date.parse(booking.startsAt) > now;
  const open = booking.status === "REQUESTED" || booking.status === "ACCEPTED";
  return (
    <li className="flex flex-col gap-3 border bg-card p-4 sm:flex-row sm:items-start sm:justify-between">
      <div className="flex min-w-0 flex-col gap-1.5">
        <p className="flex flex-wrap items-center gap-2">
          <Link href={`/stations/${booking.stationSlug}`} className="font-semibold hover:text-primary">{booking.stationName}</Link>
          <BookingStatusBadge status={booking.status} />
        </p>
        <p className="text-sm tabular-nums">
          {formatBookingTime(booking.startsAt)}
          {booking.serviceName && <span className="text-muted-foreground"> · {booking.serviceName}</span>}
        </p>
        {booking.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">The station said:</span> &ldquo;{booking.ownerMessage}&rdquo;</p>}
      </div>
      {open && upcoming && (
        <ConfirmDialog trigger={<Button variant="outline" size="sm">Cancel booking</Button>}
          title="Cancel this booking?" description={`${booking.stationName}, ${formatBookingTime(booking.startsAt)}. We'll tell the station.`}
          confirmLabel="Cancel booking" destructive
          onConfirm={async () => {
            try {
              await stationsApi.cancelBooking(booking.id);
              await queryClient.invalidateQueries({ queryKey: stationKeys.myBookings });
              toast.success("Booking cancelled");
            } catch (error) {
              toast.error(errorMessage(error));
            }
          }} />
      )}
    </li>
  );
}

/** The signed-in person's bookings at stations, newest first. */
export function MyBookings() {
  const query = useMyBookings();
  const now = useNowMs();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My bookings" description="Times you've asked for at service, wash and charging stations. The station confirms each one." />
      <QueryState query={query} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<CalendarClockIcon />} title="No bookings yet"
            action={<Button asChild variant="outline"><Link href="/stations">Find a station</Link></Button>}>
            Find a station near you, pick a time and the station confirms it.
          </EmptyState>
        }>
        {(list) => (
          <ul aria-label="Bookings" className="flex flex-col gap-3">
            {list.map((booking) => <Row key={booking.id} booking={booking} now={now} />)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
