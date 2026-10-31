"use client";

import { ChevronRightIcon, PlusIcon, RouteIcon } from "lucide-react";
import Link from "next/link";
import { useSearchParams } from "next/navigation";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { formatDays } from "@/lib/rentals/format";
import { PURPOSE_LABELS, dayCount, tripDays } from "@/lib/trips/format";
import { useMyTrips } from "@/lib/trips/hooks";
import type { TripSummary } from "@/lib/trips/types";
import { TripBusBadge } from "./parts";
import { TripForm } from "./trip-form";

/** The signed-in traveller's trips, the latest first, each with where its bus stands. */
export function MyTrips() {
  const query = useMyTrips();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My trips" description="Plan a trip day by day, ask buses that come with their crew, and confirm the price you like."
        actions={<Button asChild><Link href="/account/trips/new"><PlusIcon /> Plan a trip</Link></Button>} />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<RouteIcon />} title="No trips yet"
            action={<Button asChild><Link href="/account/trips/new"><PlusIcon /> Plan a trip</Link></Button>}>
            A tour, a pilgrimage, a school trip or a staff outing: plan the days, and operators send prices for the whole trip.
          </EmptyState>
        }>
        {(list) => <ul aria-label="Trips" className="flex flex-col gap-3">{list.map((trip) => <TripRow key={trip.id} trip={trip} />)}</ul>}
      </QueryState>
    </div>
  );
}

function TripRow({ trip }: { trip: TripSummary }) {
  return (
    <li>
      <Link href={`/account/trips/${trip.id}`} className="flex items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        <span className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="flex flex-wrap items-center gap-2">
            <span className="font-semibold">{trip.title}</span>
            <TripBusBadge status={trip.busStatus} cancelled={trip.cancelled} />
          </span>
          <span className="text-sm text-muted-foreground tabular-nums">
            {formatDays(trip.startsOn, trip.endsOn)} · {dayCount(tripDays(trip.startsOn, trip.endsOn).length)} · {trip.groupSize} people
            · {PURPOSE_LABELS[trip.purpose]}{trip.distanceKm > 0 && ` · about ${trip.distanceKm} km`}
          </span>
          {trip.confirmedBus && <span className="text-sm">Bus: <span className="font-medium">{trip.confirmedBus}</span></span>}
          {!trip.confirmedBus && trip.quotes > 0 && (
            <span className="text-sm font-semibold text-primary">{trip.quotes} {trip.quotes === 1 ? "price" : "prices"} to look at</span>
          )}
        </span>
        <ChevronRightIcon aria-hidden className="size-5 shrink-0 text-muted-foreground" />
      </Link>
    </li>
  );
}

/** A new trip. Coming from a bus's page (`?bus=`), saving goes back there to ask it. */
export function NewTripPage() {
  const bus = useSearchParams().get("bus") ?? undefined;
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/trips">My trips</BackLink>
      <BlockHeading title="Plan a trip" description="Your group, your days and where you'll go. Only you see it, and the operators you ask for a price." />
      <TripForm bus={bus} />
    </div>
  );
}
