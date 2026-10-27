import type { Metadata } from "next";
import { MyBookings } from "@/components/stations/my-bookings";

export const metadata: Metadata = { title: "My bookings", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyBookingsPage() {
  return <MyBookings />;
}
