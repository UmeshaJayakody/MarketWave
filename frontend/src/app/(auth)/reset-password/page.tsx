import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/auth/reset-password-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { Skeleton } from "@/components/ui/skeleton";

export const metadata: Metadata = { title: "Choose a new password", robots: { index: false } };

export default function Page() {
  return (
    <AuthShell visual="recovery">
      <Suspense fallback={<Skeleton className="h-96 w-full" />}>
        <ResetPasswordForm />
      </Suspense>
    </AuthShell>
  );
}
