"use client";

import { useQueryClient } from "@tanstack/react-query";
import { BusFrontIcon, CarFrontIcon, CheckIcon, ExternalLinkIcon, EyeOffIcon, FlagIcon, PhoneIcon, XIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useState } from "react";
import { toast } from "sonner";
import { Stars } from "@/components/stations/parts";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { ReasonDialog } from "@/components/ui/reason-dialog";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { refreshRentals } from "@/lib/rentals/actions";
import { rentalsApi } from "@/lib/rentals/api";
import { CATEGORY_LABELS, DRIVER_LABELS, lkr } from "@/lib/rentals/format";
import { rentalKeys, usePendingVehicles, useRentalReports } from "@/lib/rentals/hooks";
import type { PendingVehicle, ReviewReport } from "@/lib/rentals/types";
import { refreshTrips } from "@/lib/trips/actions";
import { tripsApi } from "@/lib/trips/api";
import { tripKeys, usePendingBuses } from "@/lib/trips/hooks";
import type { PendingBus } from "@/lib/trips/types";

const REJECT_PRESETS = [
  "Add clear photos of the vehicle",
  "The price looks wrong",
  "The details don't match the photos",
  "The phone number doesn't work",
];

const REPORT_REASONS: Record<ReviewReport["reason"], string> = { FALSE: "not true", OFFENSIVE: "offensive", SPAM: "spam", OTHER: "other" };

/** Staff: new rental vehicles and trip buses to approve (once each), and reported reviews. */
export function AdminRentals() {
  const [view, setView] = useState<"pending" | "buses" | "reports">("pending");
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Rentals and trips" description="Check each new vehicle and bus once: after approval the owner's edits go live without review."
        actions={<SegmentedControl label="Show" value={view} onValueChange={setView}
          segments={[{ value: "pending", label: "Vehicles" }, { value: "buses", label: "Trip buses" }, { value: "reports", label: "Reported reviews" }]} />} />
      {view === "pending" ? <Pending /> : view === "buses" ? <PendingBuses /> : <Reports />}
    </div>
  );
}

function Pending() {
  const query = usePendingVehicles();
  return (
    <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
      empty={<EmptyState icon={<CarFrontIcon />} title="Nothing waiting">New rental vehicles show here until someone approves or turns them down.</EmptyState>}>
      {(list) => <ul aria-label="Vehicles waiting" className="flex flex-col gap-3">{list.map((vehicle) => <PendingRow key={vehicle.id} vehicle={vehicle} />)}</ul>}
    </QueryState>
  );
}

function PendingRow({ vehicle }: { vehicle: PendingVehicle }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const done = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: rentalKeys.pending });
    await refreshRentals();
    toast.success(message);
  };
  return (
    <li className="flex flex-col gap-4 border bg-card p-4 sm:flex-row">
      {vehicle.imageUrl ? <Image src={vehicle.imageUrl} alt="" width={160} height={120} unoptimized className="aspect-[4/3] w-full shrink-0 bg-subtle object-cover sm:w-40" />
        : <span className="grid aspect-[4/3] w-full shrink-0 place-items-center bg-subtle text-xs text-muted-foreground sm:w-40">No photo</span>}
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <p className="font-semibold">{vehicle.title}</p>
        <p className="text-sm text-muted-foreground">
          {CATEGORY_LABELS[vehicle.category]} · {vehicle.make} {vehicle.model} {vehicle.year} · {vehicle.city} · {lkr(vehicle.dailyRate)} a day · {DRIVER_LABELS[vehicle.driverOption]}
        </p>
        <p className="flex flex-wrap gap-x-4 text-sm">
          <span>{vehicle.hostName}</span>
          <a href={`tel:${vehicle.hostPhone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline"><PhoneIcon className="size-3.5" /> {vehicle.hostPhone}</a>
          <Link href={`/rentals/${vehicle.slug}`} target="_blank" className="flex items-center gap-1 text-primary hover:underline">Preview <ExternalLinkIcon className="size-3.5" /></Link>
        </p>
        {vehicle.submittedAt && <p className="text-xs text-muted-foreground"><RelativeTime iso={vehicle.submittedAt} prefix="Sent " /></p>}
      </div>
      <div className="flex shrink-0 gap-2 sm:flex-col">
        <Button size="sm" pending={busy} onClick={async () => {
          setBusy(true);
          try {
            await rentalsApi.approve(vehicle.id);
            await done(`${vehicle.title} is up for rent`);
          } catch (error) {
            toast.error(errorMessage(error));
          } finally {
            setBusy(false);
          }
        }}><CheckIcon /> Approve</Button>
        <ReasonDialog trigger={<Button size="sm" variant="outline"><XIcon /> Turn down</Button>}
          title={`Turn down ${vehicle.title}?`} description="The owner sees the reason, fixes the vehicle and sends it again."
          presets={REJECT_PRESETS} confirmLabel="Turn down"
          onConfirm={async (reason) => {
            try {
              await rentalsApi.reject(vehicle.id, reason);
              await done("Turned down. The owner has been told why.");
            } catch (error) {
              toast.error(errorMessage(error));
            }
          }} />
      </div>
    </li>
  );
}

function PendingBuses() {
  const query = usePendingBuses();
  return (
    <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
      empty={<EmptyState icon={<BusFrontIcon />} title="No buses waiting">New trip buses show here until someone approves or turns them down.</EmptyState>}>
      {(list) => <ul aria-label="Buses waiting" className="flex flex-col gap-3">{list.map((bus) => <PendingBusRow key={bus.id} bus={bus} />)}</ul>}
    </QueryState>
  );
}

const BUS_REJECT_PRESETS = [
  "Add clear photos of the bus, outside and inside",
  "Add the route permit and insurance",
  "The crew details look incomplete",
  "The phone number doesn't work",
];

function PendingBusRow({ bus }: { bus: PendingBus }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const done = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: tripKeys.pending });
    await refreshTrips();
    toast.success(message);
  };
  return (
    <li className="flex flex-col gap-4 border bg-card p-4 sm:flex-row">
      {bus.imageUrl ? <Image src={bus.imageUrl} alt="" width={160} height={120} unoptimized className="aspect-[4/3] w-full shrink-0 bg-subtle object-cover sm:w-40" />
        : <span className="grid aspect-[4/3] w-full shrink-0 place-items-center bg-subtle text-xs text-muted-foreground sm:w-40">No photo</span>}
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <p className="font-semibold">{bus.name}</p>
        <p className="text-sm text-muted-foreground">{bus.make} {bus.model} {bus.year} · {bus.seats} seats · {bus.city}</p>
        <p className="text-sm">Driver {bus.driverName ?? "?"} · conductor {bus.conductorName ?? "?"}</p>
        <p className="flex flex-wrap gap-x-4 text-sm">
          <span>{bus.operatorName}</span>
          <a href={`tel:${bus.operatorPhone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline"><PhoneIcon className="size-3.5" /> {bus.operatorPhone}</a>
          <Link href={`/trips/buses/${bus.slug}`} target="_blank" className="flex items-center gap-1 text-primary hover:underline">Preview <ExternalLinkIcon className="size-3.5" /></Link>
        </p>
        {bus.submittedAt && <p className="text-xs text-muted-foreground"><RelativeTime iso={bus.submittedAt} prefix="Sent " /></p>}
      </div>
      <div className="flex shrink-0 gap-2 sm:flex-col">
        <Button size="sm" pending={busy} onClick={async () => {
          setBusy(true);
          try {
            await tripsApi.approve(bus.id);
            await done(`${bus.name} takes trips now`);
          } catch (error) {
            toast.error(errorMessage(error));
          } finally {
            setBusy(false);
          }
        }}><CheckIcon /> Approve</Button>
        <ReasonDialog trigger={<Button size="sm" variant="outline"><XIcon /> Turn down</Button>}
          title={`Turn down ${bus.name}?`} description="The operator sees the reason, fixes the bus and sends it again."
          presets={BUS_REJECT_PRESETS} confirmLabel="Turn down"
          onConfirm={async (reason) => {
            try {
              await tripsApi.reject(bus.id, reason);
              await done("Turned down. The operator has been told why.");
            } catch (error) {
              toast.error(errorMessage(error));
            }
          }} />
      </div>
    </li>
  );
}

function Reports() {
  const query = useRentalReports();
  const queryClient = useQueryClient();
  const act = async (report: ReviewReport, hide: boolean) => {
    try {
      if (hide) await (report.subject === "BUS" ? tripsApi.hideReview : rentalsApi.hideReview)(report.reviewId);
      else await rentalsApi.dismissReport(report.id);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.reports });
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
                  <Link href={`${report.subject === "BUS" ? "/trips/buses" : "/rentals"}/${report.vehicleSlug}#reviews`} className="font-semibold hover:text-primary">
                    {report.vehicleTitle}
                  </Link>
                  {report.subject === "BUS" && <span className="text-muted-foreground"> (trip bus)</span>}
                  <span className="text-muted-foreground"> · reported as {REPORT_REASONS[report.reason]}</span>
                </p>
                <p className="flex items-center gap-2 text-sm"><span className="font-medium">{report.authorName}</span> <Stars value={report.rating} />
                  <span className="sr-only">{report.rating} of 5 stars</span></p>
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
