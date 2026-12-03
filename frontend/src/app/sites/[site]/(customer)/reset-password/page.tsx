import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/auth/reset-password-form";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";

export const metadata: Metadata = { title: "Choose a new password" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteResetPasswordPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<LogoLoader neutral className="h-96" />}>
        <ResetPasswordForm />
      </Suspense>
    </SiteAuthShell>
  );
}
