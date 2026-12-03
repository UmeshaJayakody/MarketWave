import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { DealerPreorderAd } from "@/components/preorders/dealer-preorder-ad";

export const metadata: Metadata = { title: "Pre-order", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SellerPreorderAdPage() {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <DealerPreorderAd />
    </Suspense>
  );
}
