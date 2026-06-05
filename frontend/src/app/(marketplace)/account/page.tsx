import type { Metadata } from "next";
import { ProfileForm } from "@/components/account/profile-form";

export const metadata: Metadata = { title: "My account", robots: { index: false } };

export default function AccountPage() {
  return <ProfileForm />;
}
