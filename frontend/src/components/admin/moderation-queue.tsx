"use client";

import { useInfiniteQuery, useQueryClient } from "@tanstack/react-query";
import { CheckIcon, FlagIcon, InboxIcon, Trash2Icon, XIcon } from "lucide-react";
import { useState } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Badge } from "@/components/ui/badge";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryError } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { refreshAdPages } from "@/lib/listings/actions";
import { moderationApi } from "@/lib/listings/api";
import { formatMileage, formatPrice, label } from "@/lib/listings/format";
import { FLAG_LABELS } from "@/lib/listings/status";
import type { ModerationQueueItem } from "@/lib/listings/types";
import { ReasonDialog } from "@/components/ui/reason-dialog";

const REJECT_PRESETS = ["Photos don't show the vehicle", "Price looks wrong", "Contact details in the description", "Duplicate of another ad"];
const REMOVE_PRESETS = ["Suspected scam", "Prohibited item", "Offensive content"];

/** Oldest first, so nobody waits longest. Automatic findings are shown next to each ad. */
export function ModerationQueue() {
  const queryClient = useQueryClient();
  const queue = useInfiniteQuery({
    queryKey: ["moderation", "queue"],
    queryFn: ({ pageParam }) => moderationApi.queue(pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
  });
  const items = queue.data?.pages.flatMap((page) => page.items) ?? [];
  const [approving, setApproving] = useState<string | null>(null);

  const decide = async (item: ModerationQueueItem, action: () => Promise<unknown>, message: string) => {
    try {
      await action();
      void refreshAdPages(item.ad.slug).catch(() => undefined);
      toast.success(message);
      await queryClient.invalidateQueries({ queryKey: ["moderation"] });
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  const approve = async (item: ModerationQueueItem) => {
    setApproving(item.ad.id);
    try {
      await decide(item, () => moderationApi.approve(item.ad.id), "Approved and published");
    } finally {
      setApproving(null);
    }
  };

  if (queue.isPending) return <div className="flex flex-col gap-3" aria-busy>{[0, 1].map((i) => <Skeleton key={i} className="h-56 rounded-xl" />)}</div>;
  if (queue.isError) return <QueryError error={queue.error} retry={() => queue.refetch()} retrying={queue.isFetching} />;
  if (items.length === 0) {
    return <EmptyState icon={<InboxIcon />} title="All caught up">No ads are waiting for review.</EmptyState>;
  }

  return (
    <div className="flex flex-col gap-4">
      <ul className="flex flex-col gap-4">
        {items.map((item) => {
          const { ad } = item;
          const photos = [...ad.photos].filter((photo) => photo.thumbUrl).sort((a, b) => a.sortOrder - b.sortOrder);
          return (
            <li key={ad.id}>
              <Card className="gap-4">
                <div className="flex flex-wrap items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p className="font-semibold">{ad.title}</p>
                    <p className="text-sm text-muted-foreground">
                      {formatPrice(ad.price, ad.currency)} &middot; {ad.vehicle.manufactureYear} {ad.vehicle.brand} {ad.vehicle.model} &middot;{" "}
                      {[formatMileage(ad.vehicle.mileageKm), label(ad.vehicle.condition), ad.city].filter(Boolean).join(" · ")}
                    </p>
                  </div>
                  <div className="flex items-center gap-2 text-xs text-muted-foreground">
                    {item.openReports > 0 && <Badge variant="destructive"><FlagIcon /> {item.openReports} report{item.openReports === 1 ? "" : "s"}</Badge>}
                    {ad.submittedAt && <span>Submitted <RelativeTime iso={ad.submittedAt} /></span>}
                  </div>
                </div>

                {photos.length > 0 && (
                  <ul className="flex gap-2 overflow-x-auto pb-1" aria-label="Photos">
                    {photos.map((photo) => (
                      <li key={photo.id} className="shrink-0">
                        <a href={photo.largeUrl ?? photo.thumbUrl ?? "#"} target="_blank" rel="noopener noreferrer">
                          {/* eslint-disable-next-line @next/next/no-img-element -- small thumbnails */}
                          <img src={photo.thumbUrl!} alt={photo.view} className="h-24 w-32 rounded-md object-cover" loading="lazy" />
                        </a>
                      </li>
                    ))}
                  </ul>
                )}

                {ad.description && <p className="line-clamp-4 text-sm whitespace-pre-line">{ad.description}</p>}

                {ad.moderationFlags.length > 0 && (
                  <Alert>
                    <p className="font-medium">Automatic checks flagged:</p>
                    <ul className="list-disc pl-5">
                      {ad.moderationFlags.map((flag) => <li key={flag}>{FLAG_LABELS[flag] ?? flag}</li>)}
                    </ul>
                  </Alert>
                )}

                <div className="flex flex-wrap gap-2">
                  <Button size="sm" onClick={() => approve(item)} pending={approving === ad.id} disabled={approving !== null}>
                    <CheckIcon /> Approve
                  </Button>
                  <ReasonDialog
                    trigger={<Button size="sm" variant="outline"><XIcon /> Reject</Button>}
                    title="Reject this ad"
                    description="The seller sees this reason and can fix the ad and submit it again."
                    presets={REJECT_PRESETS}
                    confirmLabel="Reject ad"
                    onConfirm={(reason) => decide(item, () => moderationApi.reject(ad.id, reason), "Ad rejected")}
                  />
                  <ReasonDialog
                    trigger={<Button size="sm" variant="ghost" className="text-destructive"><Trash2Icon /> Remove</Button>}
                    title="Remove this ad"
                    description="For policy violations. The ad is taken down for good and the seller can't resubmit it."
                    presets={REMOVE_PRESETS}
                    confirmLabel="Remove ad"
                    onConfirm={(reason) => decide(item, () => moderationApi.remove(ad.id, reason), "Ad removed")}
                  />
                </div>
              </Card>
            </li>
          );
        })}
      </ul>
      {queue.hasNextPage && (
        <Button variant="outline" onClick={() => queue.fetchNextPage()} pending={queue.isFetchingNextPage} className="self-center">
          Show more
        </Button>
      )}
    </div>
  );
}
