"use client";

import { MegaphoneIcon } from "lucide-react";
import { useState } from "react";
import { Alert } from "@/components/ui/alert";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { useTaxonomy } from "@/lib/listings/hooks";
import { useWantedBoard } from "@/lib/wanted/hooks";
import { cn } from "@/lib/utils";
import { WantedCard } from "./wanted-card";

/** Open wanted requests, newest first, filtered by category. */
export function WantedBoard() {
  const [category, setCategory] = useState<string>();
  const taxonomy = useTaxonomy();
  const board = useWantedBoard(category);
  const chip = (active: boolean) =>
    cn("rounded-pill border px-3 py-1 text-sm transition", active ? "border-primary bg-primary/10 text-primary" : "hover:border-primary/50");

  return (
    <div className="flex flex-col gap-5">
      <div role="group" aria-label="Category" className="flex flex-wrap gap-2">
        <button type="button" aria-pressed={!category} onClick={() => setCategory(undefined)} className={chip(!category)}>All</button>
        {taxonomy.data?.categories.map((option) => (
          <button key={option.slug} type="button" aria-pressed={category === option.slug}
            onClick={() => setCategory(option.slug)} className={chip(category === option.slug)}>
            {option.name}
          </button>
        ))}
      </div>
      {board.isError ? (
        <Alert variant="error">{errorMessage(board.error)}</Alert>
      ) : !board.data ? (
        <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">{[0, 1, 2].map((i) => <Skeleton key={i} className="h-44" />)}</div>
      ) : board.data.length === 0 ? (
        <div className="flex flex-col items-center gap-2 rounded-xl border px-6 py-16 text-center text-muted-foreground">
          <MegaphoneIcon className="size-10" />
          <p>No wanted requests here yet. Post one and sellers with a vehicle that fits can offer it to you.</p>
        </div>
      ) : (
        <ul aria-label="Wanted requests" className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {board.data.map((request) => <li key={request.id}><WantedCard request={request} /></li>)}
        </ul>
      )}
    </div>
  );
}
