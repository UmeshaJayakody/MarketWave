import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/components/auth/login-form";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";

export const metadata: Metadata = { title: "Sign in" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteLoginPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<LogoLoader neutral className="h-96" />}>
        <LoginForm />
      </Suspense>
    </SiteAuthShell>
  );
}
