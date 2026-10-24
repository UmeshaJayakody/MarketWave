import type { Metadata } from "next";
import { RentalProfilePage } from "@/components/rentals/owner-area";

export const metadata: Metadata = { title: "Your rental profile", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <RentalProfilePage />;
}
