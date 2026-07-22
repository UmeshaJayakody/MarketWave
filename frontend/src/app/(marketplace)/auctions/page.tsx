import type { Metadata } from "next";
import { LiveAuctions } from "@/components/auctions/live-auctions";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = {
  title: "Vehicle auctions",
  description: "Bid on cars, SUVs and more from sellers across Sri Lanka. Auctions end on time; a last-minute bid extends them.",
};

// Live prices and countdowns, loaded in the browser and kept current there.
export const instant = false;

export default function AuctionsPage() {
  return (
    <Container className="flex flex-col gap-6 py-10">
      <div>
        <h1 className="text-3xl font-bold tracking-tight">Auctions</h1>
        <p className="text-muted-foreground">Running now, ending soonest first. A bid in the last 2 minutes extends the auction.</p>
      </div>
      <LiveAuctions />
    </Container>
  );
}
