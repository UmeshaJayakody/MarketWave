import type { Metadata } from "next";
import { Suspense } from "react";
import { PreorderDetail } from "@/components/preorders/preorder-detail";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "My pre-order" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SitePreorderPage() {
  return (
    <Suspense fallback={<Skeleton className="h-96 w-full" />}>
      <PreorderDetail />
    </Suspense>
  );
}
