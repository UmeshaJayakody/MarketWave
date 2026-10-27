"use client";

import { CalendarClockIcon, CarFrontIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { useMyPreorders } from "@/lib/preorders/hooks";
import { PREORDER_STATUS, progress } from "@/lib/preorders/status";
import { usePaths } from "@/lib/sites/customer";
import type { Registration } from "@/lib/preorders/types";
import { StageProgress } from "./parts";

function Row({ registration }: { registration: Registration }) {
  const status = PREORDER_STATUS[registration.status];
  const paths = usePaths();
  return (
    <li>
      <Link href={paths.preorder(registration.id)}
        className="flex gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        {registration.imageUrl ? (
          <Image src={registration.imageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 shrink-0 bg-subtle object-cover" />
        ) : (
          <span className="flex h-[72px] w-24 shrink-0 items-center justify-center bg-subtle text-muted-foreground">
            <CarFrontIcon className="size-6" />
          </span>
        )}
        <span className="flex min-w-0 flex-1 flex-col gap-2">
          <span className="flex items-start justify-between gap-2">
            <span className="line-clamp-1 font-semibold">{registration.title}</span>
            <Badge variant={status.variant}>{status.label}</Badge>
          </span>
          {registration.status === "ACTIVE" || registration.status === "COMPLETED" ? (
            <span className="flex flex-col gap-1.5">
              <span className="text-sm">
                <span className="text-muted-foreground">Now: </span>
                <span className="font-medium">{registration.stageLabel}</span>
                <span className="text-muted-foreground tabular-nums"> · step {registration.stageIndex + 1} of {registration.stageCount}</span>
              </span>
              <StageProgress value={progress(registration)} label={`${registration.title}: progress`} />
            </span>
          ) : (
            <span className="text-sm text-muted-foreground">{registration.closedReason ?? "Closed"}</span>
          )}
          <span className="text-xs text-muted-foreground"><RelativeTime iso={registration.createdAt} prefix="Registered " /></span>
        </span>
      </Link>
    </li>
  );
}

/** The vehicles the signed-in buyer has pre-ordered, and how far each has got. */
export function MyPreorders() {
  const query = useMyPreorders();
  const paths = usePaths();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My pre-orders" description="Vehicles you've registered for. The dealer updates each one as it travels." />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<CalendarClockIcon />} title="No pre-orders yet"
            action={<Button asChild variant="outline"><Link href={paths.browsePreorders}>See vehicles on pre-order</Link></Button>}>
            Dealers list vehicles that are on their way. Register for one to take a place and follow it here.
          </EmptyState>
        }>
        {(list) => (
          <ul aria-label="Pre-orders" className="flex flex-col gap-3">
            {list.map((registration) => <Row key={registration.id} registration={registration} />)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
