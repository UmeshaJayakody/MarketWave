import { Suspense } from "react";
import { ManageStationLayout } from "@/components/stations/owner-pages";
import { Skeleton } from "@/components/ui/skeleton";

export default function ManageStationRouteLayout({ children }: LayoutProps<"/account/stations/[id]">) {
  return (
    <Suspense fallback={<Skeleton className="h-96" />}>
      <ManageStationLayout>{children}</ManageStationLayout>
    </Suspense>
  );
}
