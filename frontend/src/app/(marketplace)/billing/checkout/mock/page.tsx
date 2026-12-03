import { Suspense } from "react";
import { MockCheckout } from "@/components/billing/mock-checkout";
import { LogoLoader } from "@/components/layout/logo-loader";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MockCheckoutPage() {
  return (
    <Suspense fallback={<LogoLoader size="section" className="mx-auto h-64 max-w-md" />}>
      <MockCheckout />
    </Suspense>
  );
}
