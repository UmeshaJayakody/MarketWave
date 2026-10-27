import type { Metadata } from "next";
import { StationForm } from "@/components/stations/station-form";
import { BackLink } from "@/components/ui/back-link";
import { BlockHeading } from "@/components/ui/headings";

export const metadata: Metadata = { title: "List a station", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function NewStationPage() {
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/stations">My stations</BackLink>
      <BlockHeading title="List a station"
        description="Free. An admin checks it once, usually within a day; after that your changes go live straight away." />
      <StationForm />
    </div>
  );
}
