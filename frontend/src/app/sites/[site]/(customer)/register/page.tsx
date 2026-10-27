import type { Metadata } from "next";
import { Suspense } from "react";
import { RegisterForm } from "@/components/auth/register-form";
import { SiteAuthShell } from "@/components/sites/site-auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Create an account" };

// The title carries the dealer's name (see the layout), which depends on the address.
export const instant = false;

export default function SiteRegisterPage() {
  return (
    <SiteAuthShell kind="signUp">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <RegisterForm />
      </Suspense>
    </SiteAuthShell>
  );
}
