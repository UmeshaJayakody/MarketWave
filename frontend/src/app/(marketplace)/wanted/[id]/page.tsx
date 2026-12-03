import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { WantedDetail } from "@/components/wanted/wanted-detail";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = { title: "Wanted request" };

// Loaded in the browser: the buyer sees their matches, sellers a way to offer a vehicle.
export const instant = false;

export default function WantedRequestPage() {
  return (
    <Container className="pt-8 pb-16 sm:pt-12">
      <Suspense fallback={<LogoLoader className="mx-auto h-96 max-w-2xl" />}>
        <WantedDetail />
      </Suspense>
    </Container>
  );
}
