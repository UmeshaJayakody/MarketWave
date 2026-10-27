"use client";

import { useParams } from "next/navigation";
import type { ReactNode } from "react";
import { Alert } from "@/components/ui/alert";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useAuthStore } from "@/lib/auth/store";
import { useManagedStation } from "@/lib/stations/hooks";
import { ManageStation } from "./manage-station";
import { StationBookings } from "./station-bookings";
import { StationForm } from "./station-form";
import { StationOffers } from "./station-offers";
import { StationReviews } from "./station-reviews";

/** The owner's pages for one station read its id from the address. */
function useStationId(): string {
  return useParams<{ id: string }>().id;
}

export function ManageStationLayout({ children }: { children: ReactNode }) {
  return <ManageStation id={useStationId()}>{children}</ManageStation>;
}

export function EditStationPage() {
  const query = useManagedStation(useStationId());
  return (
    <QueryState query={query} loading={<Skeleton className="h-[480px]" />}>
      {(station) => <StationForm key={station.id} station={station} />}
    </QueryState>
  );
}

export function StationBookingsPage() {
  return <StationBookings stationId={useStationId()} />;
}

export function StationOffersPage() {
  return <StationOffers stationId={useStationId()} />;
}

/** The station's reviews with Reply under each; they only exist once it is live. */
export function StationReviewsPage() {
  const query = useManagedStation(useStationId());
  // Only the owner gets here (station-service answers 404 to anyone else).
  const ownerId = useAuthStore((state) => state.user?.id ?? "");
  return (
    <QueryState query={query} loading={<Skeleton className="h-40" />}>
      {(station) => station.status === "APPROVED" ? (
        <StationReviews stationId={station.id} slug={station.slug} ownerId={ownerId} />
      ) : (
        <Alert>Reviews open once the station is approved.</Alert>
      )}
    </QueryState>
  );
}
