import type { Metadata } from "next";
import { NewBusPage } from "@/components/trips/operator-area";

export const metadata: Metadata = { title: "Add a trip bus", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <NewBusPage />;
}
