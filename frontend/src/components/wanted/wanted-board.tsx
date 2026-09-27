"use client";

import { MegaphoneIcon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { useTaxonomy } from "@/lib/listings/hooks";
import { useWantedBoard } from "@/lib/wanted/hooks";
import { cn } from "@/lib/utils";
import { WantedCard } from "./wanted-card";

/** Open wanted requests, newest first, filtered by category. */
export function WantedBoard() {
  const [category, setCategory] = useState<string>();
  const taxonomy = useTaxonomy();
  const board = useWantedBoard(category);
  const categoryName = taxonomy.data?.categories.find((option) => option.slug === category)?.name;

  return (
    <div className="flex flex-col gap-5">
      <ChipGroup label="Category">
        <Chip variant="choice" asChild>
          <button type="button" aria-pressed={!category} onClick={() => setCategory(undefined)}>All</button>
        </Chip>
        {taxonomy.data?.categories.map((option) => (
          <Chip key={option.slug} variant="choice" asChild>
            <button type="button" aria-pressed={category === option.slug} onClick={() => setCategory(option.slug)}>
              {option.name}
            </button>
          </Chip>
        ))}
      </ChipGroup>
      <QueryState query={board}
        loading={<div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-44" />)}</div>}
        isEmpty={(requests) => requests.length === 0}
        empty={
          <EmptyState icon={<MegaphoneIcon />}
            title={categoryName ? `Nobody is looking for ${categoryName.toLowerCase()} yet` : "No wanted requests yet"}
            action={<Button asChild variant="outline"><Link href="/wanted/new">Post a wanted request</Link></Button>}>
            Post one, and sellers with a vehicle that fits can offer it to you.
          </EmptyState>
        }>
        {(requests) => (
          // The previous category stays on screen, dimmed, while the next one loads.
          <ul aria-label="Wanted requests" aria-busy={board.isPlaceholderData || undefined}
            className={cn("grid gap-4 transition-opacity sm:grid-cols-2 lg:grid-cols-3", board.isPlaceholderData && "opacity-60")}>
            {requests.map((request) => <li key={request.id}><WantedCard request={request} /></li>)}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
