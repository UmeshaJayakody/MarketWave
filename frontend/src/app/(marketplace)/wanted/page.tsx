import { MegaphoneIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { WantedBoard } from "@/components/wanted/wanted-board";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";

export const metadata: Metadata = {
  title: "Wanted: vehicles buyers are looking for",
  description: "Buyers post the vehicle they want and their budget. Have one that fits? Offer it to them.",
};

// Loaded in the browser, with the viewer's session to mark their own requests.
export const instant = false;

export default function WantedPage() {
  return (
    <>
      <PageHeader eyebrow="Buyers are looking" title="Wanted"
        description="Buyers looking for a vehicle, with their budget. Have one that fits? Offer it to them."
        actions={<Button asChild><Link href="/wanted/new"><MegaphoneIcon /> Post a wanted request</Link></Button>} />
      <Container className="flex flex-col gap-8 pt-8 pb-16 sm:pt-10">
        <WantedBoard />
      </Container>
    </>
  );
}
