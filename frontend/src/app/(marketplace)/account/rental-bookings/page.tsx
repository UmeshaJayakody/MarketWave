import type { Metadata } from "next";
import { MyRentals } from "@/components/rentals/my-rentals";

export const metadata: Metadata = { title: "My rentals", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <MyRentals />;
}
