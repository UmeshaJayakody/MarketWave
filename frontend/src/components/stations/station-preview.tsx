"use client";

import { MapPinOffIcon } from "lucide-react";
import Link from "next/link";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { useAuthStore } from "@/lib/auth/store";
import { useStationPreview } from "@/lib/stations/hooks";
import { StationView } from "./station-view";

/**
 * A station the public can't see (waiting for approval, turned down or taken down): its owner
 * and staff see it as it will look, with a note; anyone else gets "not found".
 */
export function StationPreview({ slug }: { slug: string }) {
  const status = useAuthStore((state) => state.status);
  const userId = useAuthStore((state) => state.user?.id);
  const query = useStationPreview(slug);

  if (status === "loading" || (status === "authenticated" && query.isPending)) {
    return <LogoLoader className="min-h-[50vh]" />;
  }
  if (query.data) {
    return (
      <div className="flex flex-col gap-6">
        <Alert>
          Only its owner and MarketWave staff can see this page until the station is approved.{" "}
          {userId === query.data.ownerId && (
            <Link href={`/account/stations/${query.data.id}`} className="font-medium underline">Manage the station</Link>
          )}
        </Alert>
        <StationView station={query.data} preview />
      </div>
    );
  }
  return (
    <EmptyState icon={<MapPinOffIcon />} title="Station not found"
      action={<Button asChild variant="outline"><Link href="/stations">Find a station</Link></Button>}>
      It may have closed or moved, or the link has a typo.
    </EmptyState>
  );
}
