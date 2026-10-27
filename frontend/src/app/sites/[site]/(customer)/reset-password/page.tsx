import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/auth/reset-password-form";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Choose a new password" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteResetPasswordPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <ResetPasswordForm />
      </Suspense>
    </SiteAuthShell>
  );
}
