"use client";

import { useQueryClient } from "@tanstack/react-query";
import { ExternalLinkIcon, SendIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState, type ReactNode } from "react";
import { toast } from "sonner";
import { BackLink } from "@/components/ui/back-link";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { stationsApi } from "@/lib/stations/api";
import { stationKeys, useManagedStation } from "@/lib/stations/hooks";
import type { OwnedStation } from "@/lib/stations/types";
import { cn } from "@/lib/utils";
import { StationStatusBadge } from "./parts";

const TABS = [
  { path: "", label: "Details" },
  { path: "/bookings", label: "Bookings" },
  { path: "/offers", label: "Offers" },
  { path: "/reviews", label: "Reviews" },
];

const reasonOf = (station: OwnedStation) => station.statusReason?.replace(/[.\s]+$/, "") ?? "no reason given";

/** Where the station stands, in words the owner can act on. */
function StatusNote({ station }: { station: OwnedStation }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const resubmit = async () => {
    setBusy(true);
    try {
      const saved = await stationsApi.resubmit(station.id);
      queryClient.setQueryData(stationKeys.manage(station.id), saved);
      await queryClient.invalidateQueries({ queryKey: stationKeys.mine });
      toast.success("Sent for approval again");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  switch (station.status) {
    case "PENDING":
      return <Alert>Waiting for an admin to check it, usually within a day. You can still change anything below.</Alert>;
    case "REJECTED":
      return (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span><span className="font-semibold">Needs changes:</span> {reasonOf(station)}. Fix the details, then send it again.</span>
            <Button size="sm" onClick={resubmit} pending={busy}><SendIcon /> Send for approval again</Button>
          </div>
        </Alert>
      );
    case "SUSPENDED":
      return <Alert variant="error"><span className="font-semibold">Taken down:</span> {reasonOf(station)}. Contact us if you think this is a mistake.</Alert>;
    default:
      return null;
  }
}

/** The owner's area for one station: its status, and tabs for details, bookings, offers and reviews. */
export function ManageStation({ id, children }: { id: string; children: ReactNode }) {
  const query = useManagedStation(id);
  const pathname = usePathname();
  const base = `/account/stations/${id}`;
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/stations">My stations</BackLink>
      <QueryState query={query} loading={<Skeleton className="h-24" />}>
        {(station) => (
          <div className="flex flex-col gap-4">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex flex-col gap-1.5">
                <h2 className="heading">{station.name}</h2>
                <div className="flex items-center gap-2 text-sm text-muted-foreground"><StationStatusBadge status={station.status} /> {station.city}</div>
              </div>
              <Button asChild variant="outline" size="sm">
                <Link href={`/stations/${station.slug}`} target="_blank">
                  {station.status === "APPROVED" ? "View the page" : "Preview the page"} <ExternalLinkIcon />
                </Link>
              </Button>
            </div>
            <StatusNote station={station} />
          </div>
        )}
      </QueryState>
      <nav aria-label="Station" className="flex gap-1 overflow-x-auto border-b">
        {TABS.map((tab) => {
          const href = base + tab.path;
          const current = tab.path === "" ? pathname === base : pathname.startsWith(href);
          return (
            <Link key={tab.label} href={href} aria-current={current ? "page" : undefined}
              className={cn("-mb-px shrink-0 border-b-2 border-transparent px-3 py-2.5 text-sm font-medium text-muted-foreground transition-colors hover:text-foreground",
                current && "border-brand text-foreground")}>
              {tab.label}
            </Link>
          );
        })}
      </nav>
      {children}
    </div>
  );
}
