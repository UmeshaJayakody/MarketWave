import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { PreorderDetail } from "@/components/preorders/preorder-detail";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function PreorderPage() {
  return (
    <Suspense fallback={<LogoLoader className="mx-auto h-96 max-w-2xl" />}>
      <PreorderDetail />
    </Suspense>
  );
}
