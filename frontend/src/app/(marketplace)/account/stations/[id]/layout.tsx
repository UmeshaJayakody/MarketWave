import { Suspense } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { ManageStationLayout } from "@/components/stations/owner-pages";

export default function ManageStationRouteLayout({ children }: LayoutProps<"/account/stations/[id]">) {
  return (
    <Suspense fallback={<LogoLoader className="h-96" />}>
      <ManageStationLayout>{children}</ManageStationLayout>
    </Suspense>
  );
}
