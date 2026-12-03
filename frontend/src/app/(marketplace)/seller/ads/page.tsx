import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { MyAds } from "@/components/seller/my-ads";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function MyAdsPage() {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <MyAds />
    </Suspense>
  );
}
