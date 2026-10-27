"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ExternalLinkIcon, FlagIcon } from "lucide-react";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { EmptyState } from "@/components/ui/empty-state";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { AdStatusBadge } from "@/components/ui/status-badge";
import { errorMessage } from "@/lib/api/problem";
import { moderationApi } from "@/lib/listings/api";

const REASONS: Record<string, string> = {
  SCAM: "Looks like a scam",
  WRONG_DETAILS: "Wrong or misleading details",
  ALREADY_SOLD: "Already sold",
  DUPLICATE: "Duplicate ad",
  OFFENSIVE: "Offensive content",
  OTHER: "Something else",
};

/** Buyer reports. Closing one records whether action was taken; takedowns happen from the ad itself. */
export function ReportsList() {
  const queryClient = useQueryClient();
  const reports = useQuery({ queryKey: ["moderation", "reports"], queryFn: moderationApi.reports });
  const [busy, setBusy] = useState<{ id: string; resolved: boolean } | null>(null);

  const close = async (reportId: string, actionTaken: boolean) => {
    setBusy({ id: reportId, resolved: actionTaken });
    try {
      await moderationApi.closeReport(reportId, actionTaken, actionTaken ? "Handled by moderator" : "No problem found");
      toast.success(actionTaken ? "Marked as resolved" : "Report dismissed");
      await queryClient.invalidateQueries({ queryKey: ["moderation"] });
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(null);
    }
  };

  return (
    <QueryState query={reports} loading={<Skeleton className="h-40 rounded-xl" />}
      isEmpty={(items) => items.length === 0}
      empty={<EmptyState icon={<FlagIcon />} title="No open reports">Reports from buyers appear here as they come in.</EmptyState>}>
      {(items) => (
        <ul className="flex flex-col gap-3">
          {items.map((report) => {
            // Only a live ad has a public page; removed or paused ones would show "not found".
            const publicPage = report.adSlug && (report.adStatus === "ACTIVE" || report.adStatus === "SOLD") ? `/ads/${report.adSlug}` : null;
            return (
              <li key={report.id}>
                <Card className="gap-3 p-4">
                  <div className="flex flex-wrap items-start justify-between gap-2">
                    <div className="flex min-w-0 flex-col gap-1">
                      <p className="font-semibold">{REASONS[report.reason] ?? report.reason}</p>
                      <p className="flex flex-wrap items-center gap-2 text-sm text-muted-foreground">
                        <span className="truncate">{report.adTitle ?? "Deleted ad"}</span>
                        {report.adStatus && <AdStatusBadge status={report.adStatus} />}
                        <span aria-hidden>·</span>
                        <RelativeTime iso={report.createdAt} />
                      </p>
                    </div>
                    {publicPage && (
                      <Button variant="link" size="sm" asChild>
                        <Link href={publicPage} target="_blank">Open ad <ExternalLinkIcon /></Link>
                      </Button>
                    )}
                  </div>
                  {report.details && <p className="text-sm whitespace-pre-line">{report.details}</p>}
                  <div className="flex flex-wrap gap-2">
                    <Button size="sm" onClick={() => close(report.id, true)} disabled={busy !== null}
                      pending={busy?.id === report.id && busy.resolved}>Resolved, action taken</Button>
                    <Button size="sm" variant="outline" onClick={() => close(report.id, false)} disabled={busy !== null}
                      pending={busy?.id === report.id && !busy.resolved}>Dismiss</Button>
                  </div>
                </Card>
              </li>
            );
          })}
        </ul>
      )}
    </QueryState>
  );
}
