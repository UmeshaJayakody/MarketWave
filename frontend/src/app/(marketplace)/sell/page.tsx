import type { Metadata } from "next";
import { Suspense } from "react";
import { RequireAuth } from "@/components/auth/require-auth";
import { AdWizard } from "@/components/seller/ad-wizard";
import { SellerGate } from "@/components/seller/seller-gate";
import { Container } from "@/components/ui/container";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Post an ad", robots: { index: false } };

export default function SellPage() {
  return (
    <Container className="flex max-w-3xl flex-col gap-6 py-10">
      <div>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Post an ad</h1>
        <p className="text-muted-foreground">Your ad is saved as a draft as you go. Nothing is public until it is reviewed.</p>
      </div>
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
