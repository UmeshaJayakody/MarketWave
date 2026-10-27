import type { Metadata } from "next";
import { SettingsForm } from "@/components/account/settings-form";

export const metadata: Metadata = { title: "Settings", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SettingsPage() {
  return <SettingsForm />;
}
