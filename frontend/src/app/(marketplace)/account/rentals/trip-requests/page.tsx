import type { Metadata } from "next";
import { TripRequests } from "@/components/trips/trip-requests";

export const metadata: Metadata = { title: "Trip requests", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <TripRequests />;
}
