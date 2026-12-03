"use client";

import { BusFrontIcon } from "lucide-react";
import Link from "next/link";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { useAuthStore } from "@/lib/auth/store";
import { useBusPreview } from "@/lib/trips/hooks";
import { BusView } from "./bus-view";

/**
 * A bus the public can't see (waiting for approval, paused or taken down): its operator and
 * staff see it as it will look, with a note; anyone else gets "not found".
 */
export function BusPreview({ slug }: { slug: string }) {
  const status = useAuthStore((state) => state.status);
  const userId = useAuthStore((state) => state.user?.id);
  const query = useBusPreview(slug);

  if (status === "loading" || (status === "authenticated" && query.isPending)) return <LogoLoader className="min-h-[50vh]" />;
  if (query.data) {
    return (
      <div className="flex flex-col gap-6">
        <Alert>
          Only its operator and MarketWave staff can see this page while it isn&apos;t taking trips.{" "}
          {userId === query.data.ownerId && (
            <Link href={`/account/rentals/buses/${query.data.id}`} className="font-medium underline">Manage the bus</Link>
          )}
        </Alert>
        <BusView bus={query.data} preview />
      </div>
    );
  }
  return (
    <EmptyState icon={<BusFrontIcon />} title="Bus not found"
      action={<Button asChild variant="outline"><Link href="/trips/buses">Find a bus for your trip</Link></Button>}>
      It may no longer take trips, or the link has a typo.
    </EmptyState>
  );
}
