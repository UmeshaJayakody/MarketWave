import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/auth/verify-email-status";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";

export const metadata: Metadata = { title: "Confirm your email" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteVerifyEmailPage() {
  return (
    <SiteAuthShell kind="signUp">
      <Suspense fallback={<LogoLoader neutral className="h-96" />}>
        <VerifyEmailStatus />
      </Suspense>
    </SiteAuthShell>
  );
}
