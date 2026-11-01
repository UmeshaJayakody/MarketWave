import type { Metadata } from "next";
import { Suspense } from "react";
import { TripRequestPage } from "@/components/trips/trip-requests";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Trip request", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return (
    <Suspense fallback={<Skeleton className="h-96" />}>
      <TripRequestPage />
    </Suspense>
  );
}
