import type { Metadata } from "next";
import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { PreorderDetail } from "@/components/preorders/preorder-detail";

export const metadata: Metadata = { title: "My pre-order" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SitePreorderPage() {
  return (
    <Suspense fallback={<LogoLoader neutral className="h-96" />}>
      <PreorderDetail />
    </Suspense>
  );
}
