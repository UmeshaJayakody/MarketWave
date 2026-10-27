import type { Metadata } from "next";
import { NotificationCenter } from "@/components/notifications/notification-center";
import { NotificationPreferences } from "@/components/notifications/notification-preferences";

export const metadata: Metadata = { title: "Notifications", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function NotificationsPage() {
  return (
    <>
      <NotificationCenter />
      <NotificationPreferences />
    </>
  );
}
