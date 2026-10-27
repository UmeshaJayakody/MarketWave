import type { Metadata } from "next";
import { AdminRentals } from "@/components/rentals/admin-rentals";

export const metadata: Metadata = { title: "Rentals" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <AdminRentals />;
}
