import { MegaphoneIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { WantedBoard } from "@/components/wanted/wanted-board";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = {
  title: "Wanted: vehicles buyers are looking for",
  description: "Buyers post the vehicle they want and their budget. Have one that fits? Offer it to them.",
};

// Loaded in the browser, with the viewer's session to mark their own requests.
export const instant = false;

export default function WantedPage() {
  return (
    <Container className="flex flex-col gap-6 py-10">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Wanted</h1>
          <p className="text-muted-foreground">Buyers looking for a vehicle. Have one that fits? Offer it to them.</p>
        </div>
        <Button asChild><Link href="/wanted/new"><MegaphoneIcon /> Post a wanted request</Link></Button>
      </div>
      <WantedBoard />
    </Container>
  );
}
