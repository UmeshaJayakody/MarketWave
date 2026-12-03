import type { Metadata } from "next";
import { Suspense } from "react";
import { ForgotPasswordForm } from "@/components/auth/forgot-password-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Forgot password", robots: { index: false } };

export default function Page() {
  return (
    <AuthShell visual="recovery">
      <Suspense fallback={<LogoLoader className="h-96" />}>
        <ForgotPasswordForm />
      </Suspense>
    </AuthShell>
  );
}
