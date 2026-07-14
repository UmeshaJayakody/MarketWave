import { Suspense } from "react";
import { MockCheckout } from "@/components/billing/mock-checkout";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MockCheckoutPage() {
  return (
    <Suspense fallback={<Skeleton className="mx-auto h-64 max-w-md" />}>
      <MockCheckout />
    </Suspense>
  );
}
