import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { EditAd } from "@/components/seller/edit-ad";

// Rendered in the browser after the session check (see layout).
export const instant = false;

export default function EditAdPage() {
  return (
    <Suspense fallback={<LogoLoader className="h-[480px]" />}>
      <EditAd />
    </Suspense>
  );
}
