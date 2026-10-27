import { Suspense } from "react";
import { PaymentReturn } from "@/components/billing/payment-return";
import { Skeleton } from "@/components/ui/skeleton";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function PaymentReturnPage() {
  return (
    <Suspense fallback={<Skeleton className="mx-auto h-64 max-w-md" />}>
      <PaymentReturn />
    </Suspense>
  );
}
