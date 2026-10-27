import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/auth/verify-email-status";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Confirm your email" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteVerifyEmailPage() {
  return (
    <SiteAuthShell kind="signUp">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <VerifyEmailStatus />
      </Suspense>
    </SiteAuthShell>
  );
}
