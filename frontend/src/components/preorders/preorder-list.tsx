"use client";

import { CalendarCheckIcon, CarFrontIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useState, type ReactNode } from "react";
import { Badge } from "@/components/ui/badge";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { formatPrice } from "@/lib/listings/format";
import { useMyPreorders, usePreorderInbox } from "@/lib/preorders/hooks";
import { PREORDER_STATUS, statusHint } from "@/lib/preorders/status";
import type { Preorder, PreorderStatus } from "@/lib/preorders/types";

function PreorderRow({ preorder }: { preorder: Preorder }) {
  const status = PREORDER_STATUS[preorder.status];
  const offer = preorder.offerAmount != null && preorder.currency ? formatPrice(preorder.offerAmount, preorder.currency) : null;
  return (
    <li>
      <Link href={`/preorders/${preorder.id}`}
        className="flex gap-3 rounded-xl border bg-card p-3 transition-colors hover:border-foreground">
        {preorder.imageUrl ? (
          <Image src={preorder.imageUrl} alt="" width={80} height={60} unoptimized className="h-[60px] w-20 shrink-0 rounded-md bg-subtle object-cover" />
        ) : (
          <span className="flex h-[60px] w-20 shrink-0 items-center justify-center rounded-md bg-subtle text-muted-foreground">
            <CarFrontIcon className="size-6" />
          </span>
        )}
        <span className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="flex items-start justify-between gap-2">
            <span className="line-clamp-1 font-semibold">{preorder.title}</span>
            <Badge variant={status.variant}>{status.label}</Badge>
          </span>
          <span className="text-sm text-muted-foreground">
            {preorder.role === "SELLER" ? `${preorder.buyerName} · ${preorder.phone}` : statusHint(preorder.status, "BUYER")}
          </span>
          <span className="text-xs text-muted-foreground">
            {offer && <>Offer {offer} · </>}
            <RelativeTime iso={preorder.createdAt} prefix="Reserved " />
          </span>
        </span>
      </Link>
    </li>
  );
}

function List({ query, empty }: { query: ReturnType<typeof useMyPreorders>; empty: ReactNode }) {
  return (
    <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0} empty={empty}>
      {(list) => (
        <ul aria-label="Reservations" className="flex flex-col gap-3">
          {list.map((preorder) => <PreorderRow key={preorder.id} preorder={preorder} />)}
        </ul>
      )}
    </QueryState>
  );
}

function Empty({ title, children }: { title: string; children: ReactNode }) {
  return <EmptyState icon={<CalendarCheckIcon />} title={title}>{children}</EmptyState>;
}

const FILTERS: { status?: PreorderStatus; label: string }[] = [
  { label: "All" },
  { status: "NEW", label: "New" },
  { status: "CONTACTED", label: "Contacted" },
  { status: "ACCEPTED", label: "Accepted" },
  { status: "REJECTED", label: "Declined" },
  { status: "CANCELLED", label: "Cancelled" },
];

/** The seller's reservations, newest first, filtered by status. */
export function SellerPreorders() {
  const [status, setStatus] = useState<PreorderStatus>();
  const inbox = usePreorderInbox(status);
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Reservations" description="Buyers who want to reserve your vehicles. Call them, then mark where it stands." />
      <ChipGroup label="Filter by status">
        {FILTERS.map((filter) => (
          <Chip key={filter.label} variant="choice" asChild>
            <button type="button" aria-pressed={status === filter.status} onClick={() => setStatus(filter.status)}>
              {filter.label}
            </button>
          </Chip>
        ))}
      </ChipGroup>
      <List query={inbox} empty={
        <Empty title={status ? "Nothing here" : "No reservations yet"}>
          {status ? "No reservations with this status." : <>Turn reservations on for a live ad from <Link href="/seller/ads" className="text-primary hover:underline">My ads</Link>.</>}
        </Empty>
      } />
    </div>
  );
}

/** The vehicles the signed-in buyer has reserved. */
export function MyPreorders() {
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My reservations" description="Vehicles you&apos;ve asked sellers to hold for you." />
      <List query={useMyPreorders()} empty={
        <Empty title="No reservations yet">
          Look for &ldquo;Taking reservations&rdquo; on an ad. <Link href="/vehicles" className="text-primary hover:underline">Browse vehicles</Link>
        </Empty>
      } />
    </div>
  );
}
