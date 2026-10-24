import type { Metadata } from "next";
import { RentalRequests } from "@/components/rentals/rental-requests";

export const metadata: Metadata = { title: "Rental requests", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <RentalRequests />;
}
