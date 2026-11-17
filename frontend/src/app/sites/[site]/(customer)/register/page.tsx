import type { Metadata } from "next";
import { Suspense } from "react";
import { RegisterForm } from "@/components/auth/register-form";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";

export const metadata: Metadata = { title: "Create an account" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteRegisterPage() {
  return (
    <SiteAuthShell kind="signUp">
      <Suspense fallback={<LogoLoader neutral className="h-96" />}>
        <RegisterForm />
      </Suspense>
    </SiteAuthShell>
  );
}
