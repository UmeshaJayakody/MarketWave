import type { Metadata } from "next";
import { Suspense } from "react";
import { BillingOverview } from "@/components/billing/billing-overview";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Ad slots and billing", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function BillingPage() {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <BillingOverview />
    </Suspense>
  );
}
