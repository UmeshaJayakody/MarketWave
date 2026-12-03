import type { Metadata } from "next";
import { MyTrips } from "@/components/trips/my-trips";

export const metadata: Metadata = { title: "My trips", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <MyTrips />;
}
