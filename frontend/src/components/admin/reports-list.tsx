"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { ExternalLinkIcon, FlagIcon } from "lucide-react";
import Link from "next/link";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Card } from "@/components/ui/card";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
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

  const close = async (reportId: string, actionTaken: boolean) => {
    try {
      await moderationApi.closeReport(reportId, actionTaken, actionTaken ? "Handled by moderator" : "No problem found");
      toast.success(actionTaken ? "Marked as resolved" : "Report dismissed");
      await queryClient.invalidateQueries({ queryKey: ["moderation"] });
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  if (reports.isPending) return <Skeleton className="h-40 rounded-xl" />;
  if (reports.isError) return <Alert variant="error">{errorMessage(reports.error)}</Alert>;
  if (reports.data.length === 0) {
    return (
      <Card className="items-center gap-2 py-14 text-center">
        <FlagIcon className="size-8 text-muted-foreground" />
        <p className="font-semibold">No open reports</p>
      </Card>
    );
  }

  return (
    <ul className="flex flex-col gap-3">
      {reports.data.map((report) => (
        <li key={report.id}>
          <Card className="gap-3 p-4">
            <div className="flex flex-wrap items-start justify-between gap-2">
              <div>
                <p className="font-semibold">{REASONS[report.reason] ?? report.reason}</p>
                <p className="text-sm text-muted-foreground">
                  {report.adTitle ?? "Deleted ad"} &middot; <RelativeTime iso={report.createdAt} />
                </p>
              </div>
              <Button variant="link" size="sm" asChild>
                <Link href={`/ads/${report.adId}`} target="_blank">Open ad <ExternalLinkIcon /></Link>
              </Button>
            </div>
            {report.details && <p className="text-sm whitespace-pre-line">{report.details}</p>}
            <div className="flex flex-wrap gap-2">
              <Button size="sm" onClick={() => close(report.id, true)}>Resolved, action taken</Button>
              <Button size="sm" variant="outline" onClick={() => close(report.id, false)}>Dismiss</Button>
            </div>
          </Card>
        </li>
      ))}
    </ul>
  );
}
