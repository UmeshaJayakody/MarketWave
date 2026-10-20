"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CheckIcon, EyeOffIcon, ExternalLinkIcon, FlagIcon, MapPinIcon, MapPinnedIcon, PhoneIcon, XIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { ReasonDialog } from "@/components/ui/reason-dialog";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { refreshFinder } from "@/lib/stations/actions";
import { stationsApi } from "@/lib/stations/api";
import { osmUrl } from "@/lib/stations/format";
import { stationKeys, usePendingStations, useReviewReports } from "@/lib/stations/hooks";
import type { PendingStation, ReviewReport } from "@/lib/stations/types";
import { Stars, StationTypes } from "./parts";

const REJECT_PRESETS = [
  "The pin isn't on the station",
  "Add a photo of the station",
  "The phone number doesn't work",
  "This isn't a service, wash or charging station",
];

const REPORT_REASONS: Record<ReviewReport["reason"], string> = {
  FALSE: "Not true", OFFENSIVE: "Offensive", SPAM: "Spam", OTHER: "Other",
};

/** Staff: new stations to approve (once each), and reported reviews. */
export function AdminStations() {
  const [view, setView] = useState<"pending" | "reports">("pending");
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Stations" description="Check each new station once: after approval the owner's edits go live without review."
        actions={<SegmentedControl label="Show" value={view} onValueChange={setView}
          segments={[{ value: "pending", label: "Waiting" }, { value: "reports", label: "Reported reviews" }]} />} />
      {view === "pending" ? <Pending /> : <Reports />}
    </div>
  );
}

function Pending() {
  const query = usePendingStations();
  return (
    <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
      empty={<EmptyState icon={<MapPinnedIcon />} title="Nothing waiting">New stations show here until someone approves or turns them down.</EmptyState>}>
      {(list) => <ul aria-label="Stations waiting" className="flex flex-col gap-3">{list.map((station) => <PendingRow key={station.id} station={station} />)}</ul>}
    </QueryState>
  );
}

function PendingRow({ station }: { station: PendingStation }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const done = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: stationKeys.pending });
    await refreshFinder();
    toast.success(message);
  };
  const approve = async () => {
    setBusy(true);
    try {
      await stationsApi.approve(station.id);
      await done(`${station.name} is live`);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <li className="flex flex-col gap-4 border bg-card p-4 sm:flex-row">
      {station.coverUrl ? (
        <Image src={station.coverUrl} alt="" width={160} height={90} unoptimized className="aspect-video w-full shrink-0 bg-subtle object-cover sm:w-40" />
      ) : (
        <span className="grid aspect-video w-full shrink-0 place-items-center bg-subtle text-xs text-muted-foreground sm:w-40">No photo</span>
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <p className="font-semibold">{station.name}</p>
        <StationTypes types={station.types} />
        <p className="flex items-center gap-1 text-sm text-muted-foreground"><MapPinIcon className="size-3.5" /> {station.address}, {station.city}</p>
        <p className="flex flex-wrap gap-x-4 text-sm">
          <a href={`tel:${station.phone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline"><PhoneIcon className="size-3.5" /> {station.phone}</a>
          <a href={osmUrl(station.latitude, station.longitude)} target="_blank" rel="noopener noreferrer" className="flex items-center gap-1 text-primary hover:underline">
            Check the pin <ExternalLinkIcon className="size-3.5" />
          </a>
          <Link href={`/stations/${station.slug}`} target="_blank" className="flex items-center gap-1 text-primary hover:underline">
            Preview <ExternalLinkIcon className="size-3.5" />
          </Link>
        </p>
        {station.description && <p className="line-clamp-3 text-sm text-muted-foreground">{station.description}</p>}
        {station.submittedAt && <p className="text-xs text-muted-foreground"><RelativeTime iso={station.submittedAt} prefix="Sent " /></p>}
      </div>
      <div className="flex shrink-0 gap-2 sm:flex-col">
        <Button size="sm" onClick={approve} pending={busy}><CheckIcon /> Approve</Button>
        <ReasonDialog trigger={<Button size="sm" variant="outline"><XIcon /> Turn down</Button>}
          title={`Turn down ${station.name}?`} description="The owner sees the reason, fixes the station and sends it again."
          presets={REJECT_PRESETS} confirmLabel="Turn down"
          onConfirm={async (reason) => {
            try {
              await stationsApi.reject(station.id, reason);
              await done("Turned down. The owner has been told why.");
            } catch (error) {
              toast.error(errorMessage(error));
            }
          }} />
      </div>
    </li>
  );
}

function Reports() {
  const query = useReviewReports();
  const queryClient = useQueryClient();
  const act = async (report: ReviewReport, hide: boolean) => {
    try {
      if (hide) await stationsApi.hideReview(report.reviewId);
      else await stationsApi.dismissReport(report.id);
      await queryClient.invalidateQueries({ queryKey: stationKeys.reports });
      if (hide) await refreshFinder();
      toast.success(hide ? "Review taken down" : "Report dismissed");
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };
  return (
    <QueryState query={query} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
      empty={<EmptyState icon={<FlagIcon />} title="No reported reviews">Reviews people report show here.</EmptyState>}>
      {(list) => (
        <ul aria-label="Reported reviews" className="flex flex-col gap-3">
          {list.map((report) => (
            <li key={report.id} className="flex flex-col gap-3 border bg-card p-4 sm:flex-row sm:items-start sm:justify-between">
              <div className="flex min-w-0 flex-col gap-1.5">
                <p className="text-sm">
                  <Link href={`/stations/${report.stationSlug}#reviews`} className="font-semibold hover:text-primary">{report.stationName}</Link>
                  <span className="text-muted-foreground"> · reported as {REPORT_REASONS[report.reason].toLowerCase()}</span>
                </p>
                <p className="flex items-center gap-2 text-sm">
                  <span className="font-medium">{report.authorName}</span> <Stars value={report.rating} />
                  <span className="sr-only">{report.rating} of 5 stars</span>
                </p>
                {report.comment && <p className="text-sm">&ldquo;{report.comment}&rdquo;</p>}
                {report.note && <p className="text-sm text-muted-foreground">Reporter: {report.note}</p>}
                <p className="text-xs text-muted-foreground"><RelativeTime iso={report.createdAt} prefix="Reported " /></p>
              </div>
              <div className="flex shrink-0 gap-2">
                <Button size="sm" variant="destructive" onClick={() => act(report, true)}><EyeOffIcon /> Take down</Button>
                <Button size="sm" variant="outline" onClick={() => act(report, false)}>Keep it</Button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </QueryState>
  );
}
