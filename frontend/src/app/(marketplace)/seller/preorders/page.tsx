import type { Metadata } from "next";
import { DealerPreorders } from "@/components/preorders/dealer-preorders";

export const metadata: Metadata = { title: "Pre-orders", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function SellerPreordersPage() {
  return <DealerPreorders />;
}
