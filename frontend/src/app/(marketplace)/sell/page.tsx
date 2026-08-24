import type { Metadata } from "next";
import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { AdWizard } from "@/components/seller/ad-wizard";
import { SellerGate } from "@/components/seller/seller-gate";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Post an ad", robots: { index: false } };

export default function SellPage() {
  return (
    <Container className="flex max-w-4xl flex-col gap-8 pt-8 pb-16 sm:pt-12">
      <PageHeader eyebrow="Sell your vehicle" title="Post an ad"
        description="Your ad is saved as a draft as you go. Nothing is public until it is reviewed." />
      <RequireAuth>
        <SellerGate>
          <Suspense fallback={<Skeleton className="h-[480px] w-full rounded-xl" />}>
            <AdWizard />
          </Suspense>
        </SellerGate>
      </RequireAuth>
    </Container>
  );
}
