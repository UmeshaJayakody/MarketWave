import type { Metadata } from "next";
import { MyWanted } from "@/components/wanted/my-wanted";

export const metadata: Metadata = { title: "My wanted requests", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyWantedPage() {
  return <MyWanted />;
}
