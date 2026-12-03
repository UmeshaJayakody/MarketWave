import { Suspense } from "react";
import { PaymentReturn } from "@/components/billing/payment-return";
import { LogoLoader } from "@/components/layout/logo-loader";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function PaymentReturnPage() {
  return (
    <Suspense fallback={<LogoLoader size="section" className="mx-auto h-64 max-w-md" />}>
      <PaymentReturn />
    </Suspense>
  );
}
