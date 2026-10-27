import { Suspense } from "react";
import { MyAds } from "@/components/seller/my-ads";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyAdsPage() {
  return (
    <Suspense fallback={<Skeleton className="h-96 w-full rounded-xl" />}>
      <MyAds />
    </Suspense>
  );
}
