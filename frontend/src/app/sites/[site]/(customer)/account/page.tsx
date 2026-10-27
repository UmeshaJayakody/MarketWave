import type { Metadata } from "next";
import { SiteAccountOverview } from "@/components/sites/site-account-area";

export const metadata: Metadata = { title: "My account" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SiteAccountPage() {
  return <SiteAccountOverview />;
}
