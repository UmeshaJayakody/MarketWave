"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { BookOpenIcon, ExternalLinkIcon, PencilIcon, PlusIcon, StarIcon, Trash2Icon } from "lucide-react";
import Link from "next/link";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { StatusBadge } from "@/components/ui/status-badge";
import { errorMessage } from "@/lib/api/problem";
import { guideKeys, guidesAdminApi } from "@/lib/guides/api";
import { categoryLabel } from "@/lib/guides/types";

/** Every Reviews & guides article, drafts first by last change: write, edit, delete. */
export function GuidesAdmin() {
  const queryClient = useQueryClient();
  const query = useQuery({ queryKey: guideKeys.all, queryFn: guidesAdminApi.list });

  return (
    <div className="flex flex-col gap-5">
      <BlockHeading title="Reviews & guides" description="Articles on the public Reviews & guides pages."
        actions={<Button asChild><Link href="/admin/guides/new"><PlusIcon /> New article</Link></Button>} />
      <QueryState query={query} loading={<Skeleton className="h-64 w-full rounded-xl" />}
        isEmpty={(guides) => guides.length === 0}
        empty={<EmptyState icon={<BookOpenIcon />} title="No articles yet"
          action={<Button asChild><Link href="/admin/guides/new">Write the first one</Link></Button>}>
          Reviews, buying guides and safety advice help buyers, and bring visitors from search engines.
        </EmptyState>}>
        {(guides) => (
          <ul className="divide-y rounded-xl border">
            {guides.map((guide) => (
              <li key={guide.id} className="flex flex-col gap-3 p-4 sm:flex-row sm:items-center sm:justify-between">
                <div className="flex min-w-0 flex-col gap-1">
                  <Link href={`/admin/guides/${guide.id}`} className="truncate font-semibold hover:text-primary">{guide.title}</Link>
                  <p className="flex flex-wrap items-center gap-x-2 gap-y-1 text-xs text-muted-foreground">
                    <StatusBadge tone={guide.status === "PUBLISHED" ? "live" : "draft"}>
                      {guide.status === "PUBLISHED" ? "Published" : "Draft"}
                    </StatusBadge>
                    {guide.featured && <span className="inline-flex items-center gap-1"><StarIcon className="size-3" /> Featured</span>}
                    <span>{categoryLabel(guide.category)}</span>
                    <span aria-hidden>·</span>
                    <span>Changed <RelativeTime iso={guide.updatedAt} /></span>
                  </p>
                </div>
                <div className="flex shrink-0 gap-2">
                  {guide.status === "PUBLISHED" && (
                    <Button size="sm" variant="ghost" asChild>
                      <Link href={`/guides/${guide.slug}`} target="_blank"><ExternalLinkIcon /> View</Link>
                    </Button>
                  )}
                  <Button size="sm" variant="outline" asChild><Link href={`/admin/guides/${guide.id}`}><PencilIcon /> Edit</Link></Button>
                  <ConfirmDialog
                    trigger={<Button size="sm" variant="ghost" className="text-destructive" aria-label={`Delete ${guide.title}`}><Trash2Icon /></Button>}
                    title="Delete this article?" confirmLabel="Delete" destructive
                    description={guide.status === "PUBLISHED" ? `“${guide.title}” is live; deleting it takes it off the site for good.` : `“${guide.title}” will be deleted for good.`}
                    onConfirm={async () => {
                      try {
                        await guidesAdminApi.remove(guide.id);
                        toast.success("Article deleted");
                        await queryClient.invalidateQueries({ queryKey: guideKeys.all });
                      } catch (error) {
                        toast.error(errorMessage(error));
                      }
                    }} />
                </div>
              </li>
            ))}
          </ul>
        )}
      </QueryState>
    </div>
  );
}
