import type { Metadata } from "next";
import { MyStations } from "@/components/stations/my-stations";

export const metadata: Metadata = { title: "My stations", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyStationsPage() {
  return <MyStations />;
}
