import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { ManageBusPage } from "@/components/trips/operator-area";

export const metadata: Metadata = { title: "Your trip bus", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function Page() {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <ManageBusPage />
    </Suspense>
  );
}
