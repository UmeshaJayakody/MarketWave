import type { Metadata } from "next";
import { MyPreorders } from "@/components/preorders/preorder-list";

export const metadata: Metadata = { title: "My pre-orders" };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SitePreordersPage() {
  return <MyPreorders />;
}
