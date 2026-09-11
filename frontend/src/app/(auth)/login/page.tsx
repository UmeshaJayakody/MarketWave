import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/components/auth/login-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Sign in", robots: { index: true } };

export default function Page() {
  return (
    <AuthShell visual="sign-in">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <LoginForm />
      </Suspense>
    </AuthShell>
  );
}
