"use client";

import { MegaphoneIcon } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useMyWanted } from "@/lib/wanted/hooks";
import { WantedCard } from "./wanted-card";

/** The signed-in buyer's wanted requests, with how many vehicles each has found. */
export function MyWanted() {
  const mine = useMyWanted();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My wanted requests"
        description="We match new vehicles to them as they are listed, and sellers can offer theirs."
        actions={<Button asChild><Link href="/wanted/new"><MegaphoneIcon /> New request</Link></Button>} />
      <QueryState query={mine} loading={<Skeleton className="h-48" />}
        isEmpty={(requests) => requests.length === 0}
        empty={
          <EmptyState icon={<MegaphoneIcon />} title="No wanted requests yet"
            action={<Button asChild variant="outline"><Link href="/wanted">See what others want</Link></Button>}>
            Tell sellers what you&apos;re looking for, and we&apos;ll show you vehicles that fit as they are listed.
          </EmptyState>
        }>
        {(requests) => (
          <ul aria-label="Wanted requests" className="grid gap-4 sm:grid-cols-2">
            {requests.map((request) => <li key={request.id}><WantedCard request={request} showMatches /></li>)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
