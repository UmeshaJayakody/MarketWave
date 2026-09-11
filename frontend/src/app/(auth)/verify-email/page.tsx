import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/auth/verify-email-status";
import { AuthShell } from "@/components/auth/auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Confirm your email", robots: { index: false } };

export default function Page() {
  return (
    <AuthShell visual="sign-up">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <VerifyEmailStatus />
      </Suspense>
    </AuthShell>
  );
}
