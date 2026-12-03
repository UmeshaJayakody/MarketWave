import type { Metadata } from "next";
import { Suspense } from "react";
import { ForgotPasswordForm } from "@/components/auth/forgot-password-form";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";

export const metadata: Metadata = { title: "Forgot password" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteForgotPasswordPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<LogoLoader neutral className="h-96" />}>
        <ForgotPasswordForm />
      </Suspense>
    </SiteAuthShell>
  );
}
