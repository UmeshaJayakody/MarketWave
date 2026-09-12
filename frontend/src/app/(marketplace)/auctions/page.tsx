import type { Metadata } from "next";
import { LiveAuctions } from "@/components/auctions/live-auctions";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";

export const metadata: Metadata = {
  title: "Vehicle auctions",
  description: "Bid on cars, SUVs and more from sellers across Sri Lanka. Auctions end on time; a last-minute bid extends them.",
};

// Live prices and countdowns, loaded in the browser and kept current there.
export const instant = false;

export default function AuctionsPage() {
  return (
    <>
      <PageHeader eyebrow="Live auctions" title="Bidding now"
        description="Running now, ending soonest first. A bid in the last 2 minutes extends the auction." />
      <Container className="flex flex-col gap-8 pt-8 pb-16 sm:pt-10">
        <LiveAuctions />
      </Container>
    </>
  );
}
