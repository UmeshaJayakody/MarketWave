import type { Metadata } from "next";
import { Suspense } from "react";
import { VerifyEmailStatus } from "@/components/auth/verify-email-status";
import { AuthShell } from "@/components/auth/auth-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Confirm your email", robots: { index: false } };

export default function Page() {
  return (
    <AuthShell visual="sign-up">
      <Suspense fallback={<LogoLoader className="h-96" />}>
        <VerifyEmailStatus />
      </Suspense>
    </AuthShell>
  );
}
