import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/components/auth/login-form";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Sign in" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteLoginPage() {
  return (
    <SiteAuthShell kind="signIn">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <LoginForm />
      </Suspense>
    </SiteAuthShell>
  );
}
