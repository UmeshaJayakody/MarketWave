import { StoreDashboard } from "@/components/sites/store-dashboard";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function StorePage() {
  return <StoreDashboard />;
}
