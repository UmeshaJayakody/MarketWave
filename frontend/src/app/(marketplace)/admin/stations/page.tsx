import type { Metadata } from "next";
import { AdminStations } from "@/components/stations/admin-stations";

export const metadata: Metadata = { title: "Stations" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function AdminStationsPage() {
  return <AdminStations />;
}
