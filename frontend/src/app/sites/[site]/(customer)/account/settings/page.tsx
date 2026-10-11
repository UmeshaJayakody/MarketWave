import type { Metadata } from "next";
import { ChangePasswordForm } from "@/components/account/change-password-form";
import { ProfileForm } from "@/components/account/profile-form";
import { NotificationPreferences } from "@/components/notifications/notification-preferences";

export const metadata: Metadata = { title: "Settings" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

/** The customer's details, password and which notifications they get. */
export default function SiteSettingsPage() {
  return (
    <>
      <ProfileForm />
      <ChangePasswordForm />
      <NotificationPreferences />
    </>
  );
}
