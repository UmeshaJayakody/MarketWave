"use client";

import { MegaphoneIcon } from "lucide-react";
import Link from "next/link";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { useMyWanted } from "@/lib/wanted/hooks";
import { WantedCard } from "./wanted-card";

/** The signed-in buyer's wanted requests, with how many vehicles each has found. */
export function MyWanted() {
  const mine = useMyWanted();
  return (
    <div className="flex flex-col gap-6">
      <div className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h2 className="text-[1.75rem] leading-tight font-bold tracking-[-0.035em]">My wanted requests</h2>
          <p className="text-muted-foreground">We match new vehicles to them as they are listed, and sellers can offer theirs.</p>
        </div>
        <Button asChild><Link href="/wanted/new"><MegaphoneIcon /> New request</Link></Button>
      </div>
      {mine.isError ? (
        <Alert variant="error">{errorMessage(mine.error)}</Alert>
      ) : !mine.data ? (
        <Skeleton className="h-48" />
      ) : mine.data.length === 0 ? (
        <p className="text-muted-foreground">No requests yet. Tell sellers what you&apos;re looking for.</p>
      ) : (
        <ul aria-label="Wanted requests" className="grid gap-4 sm:grid-cols-2">
          {mine.data.map((request) => <li key={request.id}><WantedCard request={request} showMatches /></li>)}
        </ul>
      )}
    </div>
  );
}
