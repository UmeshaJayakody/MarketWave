"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { BellIcon, BellOffIcon, SearchIcon, Trash2Icon } from "lucide-react";
import Link from "next/link";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { savedSearchApi } from "@/lib/search/api";
import { describeQuery } from "@/lib/search/params";
import type { SavedSearch } from "@/lib/search/types";

const KEY = ["saved-searches"] as const;

export function SavedSearches() {
  const queryClient = useQueryClient();
  const searches = useQuery({ queryKey: KEY, queryFn: savedSearchApi.list });

  const replace = (id: string, change: (search: SavedSearch) => SavedSearch) =>
    queryClient.setQueryData<SavedSearch[]>(KEY, (list) => list?.map((item) => (item.id === id ? change(item) : item)));

  // Optimistic: the switch flips at once, and flips back if the server says no.
  const toggleAlerts = async (search: SavedSearch) => {
    const alertsEnabled = !search.alertsEnabled;
    replace(search.id, (item) => ({ ...item, alertsEnabled }));
    try {
      const updated = await savedSearchApi.update(search.id, { alertsEnabled });
      replace(search.id, () => updated);
    } catch (error) {
      replace(search.id, (item) => ({ ...item, alertsEnabled: !alertsEnabled }));
      toast.error(errorMessage(error));
    }
  };

  const remove = async (search: SavedSearch) => {
    try {
      await savedSearchApi.remove(search.id);
      queryClient.setQueryData<SavedSearch[]>(KEY, (list) => list?.filter((item) => item.id !== search.id));
      toast.success("Saved search deleted");
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <div className="flex flex-col gap-4">
      <BlockHeading title="Saved searches" description="With alerts on, we tell you when a new ad matches. Up to 20 searches." />
      <QueryState query={searches} loading={<Skeleton className="h-32 w-full rounded-xl" />}
        isEmpty={(list) => list.length === 0}
        empty={<EmptyState icon={<BellIcon />} title="No saved searches yet"
          action={<Button asChild variant="outline"><Link href="/vehicles">Browse vehicles</Link></Button>}>
          Search for a vehicle, then choose “Save search” to get alerts for new matches.
        </EmptyState>}>
        {(list) => (
          <ul className="flex flex-col gap-3">
            {list.map((search) => (
              <li key={search.id}>
                <Card className="gap-3 p-4">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="min-w-0">
                      <p className="font-semibold">{search.name}</p>
                      <p className="text-sm text-muted-foreground">{describeQuery(search.queryString)}</p>
                    </div>
                    <p className="text-xs text-muted-foreground">
                      {search.matchCount > 0 ? (
                        <>
                          {search.matchCount} {search.matchCount === 1 ? "new ad matched" : "new ads matched"} since saved
                          {search.lastMatchedAt && <> · last <RelativeTime iso={search.lastMatchedAt} /></>}
                        </>
                      ) : (
                        <>Saved <RelativeTime iso={search.createdAt} /></>
                      )}
                    </p>
                  </div>
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" asChild>
                      <Link href={search.queryString ? `/vehicles?${search.queryString}` : "/vehicles"}>
                        <SearchIcon /> Show results
                      </Link>
                    </Button>
                    <Button size="sm" variant="outline" onClick={() => toggleAlerts(search)} aria-pressed={search.alertsEnabled}>
                      {search.alertsEnabled ? <BellIcon /> : <BellOffIcon />}
                      {search.alertsEnabled ? "Alerts on" : "Alerts off"}
                    </Button>
                    <ConfirmDialog
                      trigger={<Button size="sm" variant="ghost" className="text-destructive"><Trash2Icon /> Delete</Button>}
                      title="Delete this saved search?"
                      description={`“${search.name}” and its alerts will be removed.`}
                      confirmLabel="Delete"
                      destructive
                      onConfirm={() => remove(search)}
                    />
                  </div>
                </Card>
              </li>
            ))}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
