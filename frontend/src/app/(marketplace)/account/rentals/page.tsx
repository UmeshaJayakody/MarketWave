import type { Metadata } from "next";
import { RentOutDashboard } from "@/components/rentals/owner-area";

export const metadata: Metadata = { title: "Rent out your vehicles", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <RentOutDashboard />;
}
