import type { Metadata } from "next";
import { SavedSearches } from "@/components/account/saved-searches";

export const metadata: Metadata = { title: "Saved searches", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SavedSearchesPage() {
  return <SavedSearches />;
}
