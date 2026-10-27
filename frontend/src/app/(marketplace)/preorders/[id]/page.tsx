import { Suspense } from "react";
import { PreorderDetail } from "@/components/preorders/preorder-detail";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function PreorderPage() {
  return (
    <Suspense fallback={<Skeleton className="mx-auto h-96 max-w-2xl" />}>
      <PreorderDetail />
    </Suspense>
  );
}
