import type { Metadata } from "next";
import { MyGarage } from "@/components/garage/my-garage";

export const metadata: Metadata = { title: "My Garage", robots: { index: false } };

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function GaragePage() {
  return <MyGarage />;
}
