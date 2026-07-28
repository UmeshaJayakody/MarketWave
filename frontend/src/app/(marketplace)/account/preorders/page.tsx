import type { Metadata } from "next";
import { MyPreorders } from "@/components/preorders/preorder-list";

export const metadata: Metadata = { title: "My reservations", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyPreordersPage() {
  return <MyPreorders />;
}
