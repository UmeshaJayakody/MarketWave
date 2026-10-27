import type { Metadata } from "next";
import { SavedAds } from "@/components/account/saved-ads";

export const metadata: Metadata = { title: "Saved vehicles" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SiteSavedPage() {
  return <SavedAds />;
}
