import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { ManageVehiclePage } from "@/components/rentals/owner-area";

export const metadata: Metadata = { title: "Your vehicle", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <ManageVehiclePage />
    </Suspense>
  );
}
