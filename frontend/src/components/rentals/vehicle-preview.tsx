"use client";

import { CarFrontIcon } from "lucide-react";
import Link from "next/link";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { useAuthStore } from "@/lib/auth/store";
import { useVehiclePreview } from "@/lib/rentals/hooks";
import { VehicleView } from "./vehicle-view";

/**
 * A vehicle the public can't see (waiting for approval, paused or taken down): its owner and
 * staff see it as it will look, with a note; anyone else gets "not found".
 */
export function VehiclePreview({ slug }: { slug: string }) {
  const status = useAuthStore((state) => state.status);
  const userId = useAuthStore((state) => state.user?.id);
  const query = useVehiclePreview(slug);

  if (status === "loading" || (status === "authenticated" && query.isPending)) return <LogoLoader className="min-h-[50vh]" />;
  if (query.data) {
    return (
      <div className="flex flex-col gap-6">
        <Alert>
          Only its owner and MarketWave staff can see this page while it isn&apos;t up for rent.{" "}
          {userId === query.data.ownerId && (
            <Link href={`/account/rentals/vehicles/${query.data.id}`} className="font-medium underline">Manage the vehicle</Link>
          )}
        </Alert>
        <VehicleView vehicle={query.data} preview />
      </div>
    );
  }
  return (
    <EmptyState icon={<CarFrontIcon />} title="Vehicle not found"
      action={<Button asChild variant="outline"><Link href="/rentals">Find a vehicle to rent</Link></Button>}>
      It may no longer be for rent, or the link has a typo.
    </EmptyState>
  );
}
