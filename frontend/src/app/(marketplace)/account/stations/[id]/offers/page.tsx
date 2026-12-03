import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { StationOffersPage } from "@/components/stations/owner-pages";

export const metadata: Metadata = { title: "Offers", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return (
    <Suspense fallback={<LogoLoader size="section" className="h-64" />}>
      <StationOffersPage />
    </Suspense>
  );
}
