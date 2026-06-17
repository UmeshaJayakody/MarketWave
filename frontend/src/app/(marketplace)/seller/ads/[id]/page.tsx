import { Suspense } from "react";
import { EditAd } from "@/components/seller/edit-ad";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function EditAdPage() {
  return (
    <Suspense fallback={<Skeleton className="h-[480px] w-full rounded-xl" />}>
      <EditAd />
    </Suspense>
  );
}
