import type { Metadata } from "next";
import { Suspense } from "react";
import { ResetPasswordForm } from "@/components/auth/reset-password-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Choose a new password", robots: { index: false } };

export default function Page() {
  return (
    <AuthShell visual="recovery">
      <Suspense fallback={<LogoLoader className="h-96" />}>
        <ResetPasswordForm />
      </Suspense>
    </AuthShell>
  );
}
