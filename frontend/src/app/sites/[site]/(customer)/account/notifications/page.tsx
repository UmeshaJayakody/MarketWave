import type { Metadata } from "next";
import { NotificationCenter } from "@/components/notifications/notification-center";

export const metadata: Metadata = { title: "Notifications" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SiteNotificationsPage() {
  return <NotificationCenter />;
}
