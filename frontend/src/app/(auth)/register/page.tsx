import type { Metadata } from "next";
import { Suspense } from "react";
import { RegisterForm } from "@/components/auth/register-form";
import { AuthShell } from "@/components/auth/auth-shell";
import { LogoLoader } from "@/components/layout/logo-loader";

export const metadata: Metadata = { title: "Create an account", robots: { index: true } };

export default function Page() {
  return (
    <AuthShell visual="sign-up">
      <Suspense fallback={<LogoLoader className="h-96" />}>
        <RegisterForm />
      </Suspense>
    </AuthShell>
  );
}
