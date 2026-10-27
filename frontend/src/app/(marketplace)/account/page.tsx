import type { Metadata } from "next";
import { ProfileForm } from "@/components/account/profile-form";

export const metadata: Metadata = { title: "My account", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function AccountPage() {
  return <ProfileForm />;
}
