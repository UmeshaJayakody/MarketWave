"use client";

import { CalendarClockIcon, ChevronRightIcon, MapPinnedIcon, PlusIcon } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useMyStations } from "@/lib/stations/hooks";
import type { StationSummary } from "@/lib/stations/types";
import { RatingLine, StationStatusBadge, StationTypes } from "./parts";

function Row({ station }: { station: StationSummary }) {
  return (
    <li>
      <Link href={`/account/stations/${station.id}`} className="flex items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        <span className="flex min-w-0 flex-1 flex-col gap-1.5">
          <span className="flex flex-wrap items-center gap-2">
            <span className="font-semibold">{station.name}</span>
            <StationStatusBadge status={station.status} />
          </span>
          <StationTypes types={station.types} />
          <span className="text-sm text-muted-foreground">{station.city}</span>
          {station.statusReason && (station.status === "REJECTED" || station.status === "SUSPENDED") && (
            <span className="text-sm text-destructive">Reason: {station.statusReason}</span>
          )}
          <span className="flex flex-wrap items-center gap-x-4 gap-y-1">
            {station.status === "APPROVED" && <RatingLine average={station.ratingAverage} count={station.ratingCount} />}
            {station.waitingBookings > 0 && (
              <span className="flex items-center gap-1 text-xs font-semibold text-primary">
                <CalendarClockIcon className="size-3.5" /> {station.waitingBookings} new {station.waitingBookings === 1 ? "request" : "requests"}
              </span>
            )}
          </span>
        </span>
        <ChevronRightIcon aria-hidden className="size-5 shrink-0 text-muted-foreground" />
      </Link>
    </li>
  );
}

/** The signed-in owner's stations, where each stands, and new booking requests. */
export function MyStations() {
  const query = useMyStations();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My stations"
        description="List your service, wash or charging station: free, and live once an admin has checked it."
        actions={<Button asChild><Link href="/account/stations/new"><PlusIcon /> List a station</Link></Button>} />
      <QueryState query={query} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<MapPinnedIcon />} title="No stations yet"
            action={<Button asChild><Link href="/account/stations/new"><PlusIcon /> List a station</Link></Button>}>
            Own a garage, a wash or EV chargers? People nearby find it on the map, see your prices and book a time.
          </EmptyState>
        }>
        {(list) => <ul aria-label="Stations" className="flex flex-col gap-3">{list.map((station) => <Row key={station.id} station={station} />)}</ul>}
      </QueryState>
    </div>
  );
}
