import type { Metadata } from "next";
import { CrewPage } from "@/components/trips/crew-area";

export const metadata: Metadata = { title: "Your crew", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return <CrewPage />;
}
