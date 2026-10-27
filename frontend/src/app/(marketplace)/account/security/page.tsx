import type { Metadata } from "next";
import { ChangePasswordForm } from "@/components/account/change-password-form";
import { SessionsList } from "@/components/account/sessions-list";

export const metadata: Metadata = { title: "Security", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SecurityPage() {
  return (
    <>
      <ChangePasswordForm />
      <SessionsList />
    </>
  );
}
