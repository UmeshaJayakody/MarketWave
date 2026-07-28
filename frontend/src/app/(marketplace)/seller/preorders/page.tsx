import type { Metadata } from "next";
import { SellerPreorders } from "@/components/preorders/preorder-list";

export const metadata: Metadata = { title: "Reservations", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SellerPreordersPage() {
  return <SellerPreorders />;
}
