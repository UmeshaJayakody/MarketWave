import type { Metadata } from "next";
import { Suspense } from "react";
import { LoginForm } from "@/components/auth/login-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Sign in", robots: { index: true } };

export default function Page() {
  return (
    <AuthShell visual="sign-in">
      <Suspense fallback={<LogoLoader className="h-96" />}>
        <LoginForm />
      </Suspense>
    </AuthShell>
  );
}
