import type { Metadata } from "next";
import { Suspense } from "react";
import { EditStationPage } from "@/components/stations/owner-pages";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Station", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return (
    <Suspense fallback={<Skeleton className="h-64" />}>
      <EditStationPage />
    </Suspense>
  );
}
