import type { Metadata } from "next";
import { Suspense } from "react";
import { DealerPreorderAd } from "@/components/preorders/dealer-preorder-ad";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Pre-order", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SellerPreorderAdPage() {
  return (
    <Suspense fallback={<Skeleton className="h-96" />}>
      <DealerPreorderAd />
    </Suspense>
  );
}
