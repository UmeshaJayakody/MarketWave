import { PricingRules } from "@/components/admin/pricing-rules";
import { RequireAuth } from "@/components/auth/require-auth";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function PricingPage() {
  return (
    <div className="flex flex-col gap-4">
      <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">Ad slot pricing</h2>
      <RequireAuth role="ADMIN">
        <PricingRules />
      </RequireAuth>
    </div>
  );
}
