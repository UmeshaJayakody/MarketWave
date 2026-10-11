import type { Metadata } from "next";
import { Suspense } from "react";
import { ForgotPasswordForm } from "@/components/auth/forgot-password-form";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Forgot password" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteForgotPasswordPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <ForgotPasswordForm />
      </Suspense>
    </SiteAuthShell>
  );
}
