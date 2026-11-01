"use client";

import { useQueryClient } from "@tanstack/react-query";
import { BusFrontIcon, CalendarClockIcon, ChevronRightIcon, ExternalLinkIcon, PauseIcon, PlayIcon, PlusIcon, SendIcon, UsersRoundIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useState } from "react";
import { toast } from "sonner";
import { VehicleStatusBadge } from "@/components/rentals/parts";
import { AvailabilityCalendar } from "@/components/rentals/availability-calendar";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { addDays } from "@/lib/rentals/format";
import { useMyHost, useToday } from "@/lib/rentals/hooks";
import { refreshTrips } from "@/lib/trips/actions";
import { tripsApi } from "@/lib/trips/api";
import { LAYOUT_LABELS } from "@/lib/trips/format";
import { tripKeys, useBusBusy, useCrew, useManagedBus, useMyBuses } from "@/lib/trips/hooks";
import type { BusSummary, OwnedBus } from "@/lib/trips/types";
import { BusForm } from "./bus-form";

/** The operator's trip buses, in the rentals dashboard: each with where it stands and its new requests. */
export function OperatorBuses() {
  const buses = useMyBuses();
  return (
    <section aria-labelledby="trip-buses" className="flex flex-col gap-4">
      <div className="flex flex-wrap items-end justify-between gap-3 border-t pt-6">
        <div className="flex flex-col gap-1">
          <h2 id="trip-buses" className="heading">Buses for trips</h2>
          <p className="text-sm text-muted-foreground">Buses that travel with your driver and conductor. Travellers send their whole schedule; you send a price.</p>
        </div>
        <div className="flex flex-wrap gap-2">
          <Button asChild variant="ghost"><Link href="/account/rentals/crew"><UsersRoundIcon /> Crew</Link></Button>
          <Button asChild variant="outline"><Link href="/account/rentals/trip-requests"><CalendarClockIcon /> Trip requests</Link></Button>
          <Button asChild><Link href="/account/rentals/buses/new"><PlusIcon /> Add a bus</Link></Button>
        </div>
      </div>
      <QueryState query={buses} loading={<Skeleton className="h-28" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<BusFrontIcon />} title="No buses yet"
            action={<Button asChild variant="outline"><Link href="/account/rentals/crew"><UsersRoundIcon /> Add your crew first</Link></Button>}>
            Add your drivers and conductors, then each bus with its crew. An admin checks each bus once.
          </EmptyState>
        }>
        {(list) => <ul aria-label="Your buses" className="flex flex-col gap-3">{list.map((bus) => <BusRow key={bus.id} bus={bus} />)}</ul>}
      </QueryState>
    </section>
  );
}

function BusRow({ bus }: { bus: BusSummary }) {
  return (
    <li>
      <Link href={`/account/rentals/buses/${bus.id}`} className="flex items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        {bus.imageUrl ? <Image src={bus.imageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 shrink-0 bg-subtle object-cover" />
          : <span className="grid h-[72px] w-24 shrink-0 place-items-center bg-subtle text-muted-foreground"><BusFrontIcon className="size-6" /></span>}
        <span className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="flex flex-wrap items-center gap-2"><span className="font-semibold">{bus.name}</span><VehicleStatusBadge status={bus.status} /></span>
          <span className="text-sm text-muted-foreground">{bus.seats} seats · with driver and conductor</span>
          {bus.statusReason && (bus.status === "REJECTED" || bus.status === "SUSPENDED") && (
            <span className="text-sm text-destructive">Reason: {bus.statusReason}</span>
          )}
          {bus.waitingRequests > 0 && (
            <span className="flex items-center gap-1 text-xs font-semibold text-primary">
              <CalendarClockIcon className="size-3.5" /> {bus.waitingRequests} new trip {bus.waitingRequests === 1 ? "request" : "requests"}
            </span>
          )}
        </span>
        <ChevronRightIcon aria-hidden className="size-5 shrink-0 text-muted-foreground" />
      </Link>
    </li>
  );
}

/** A new bus: the operator needs their rental profile and crew first. */
export function NewBusPage() {
  const host = useMyHost();
  const crew = useCrew();
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Add a bus for trips" description="Free. An admin checks it once, usually within a day; after that your changes go live straight away." />
      <QueryState query={host} loading={<Skeleton className="h-96" />}>
        {(profile) => profile ? (
          <QueryState query={crew} loading={<Skeleton className="h-96" />}>
            {(members) => <BusForm host={profile} crew={members} />}
          </QueryState>
        ) : (
          <Alert>Set up your rental profile first. <Link href="/account/rentals" className="font-medium underline">Make it now</Link></Alert>
        )}
      </QueryState>
    </div>
  );
}

/** One bus: where it stands, pause or send again, its booked days, and its details. */
export function ManageBusPage() {
  const { id } = useParams<{ id: string }>();
  const bus = useManagedBus(id);
  const host = useMyHost();
  const crew = useCrew();
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <QueryState query={bus} loading={<Skeleton className="h-96" />}>
        {(data) => (
          <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex flex-col gap-1.5">
                <h2 className="heading">{data.name}</h2>
                <div className="flex items-center gap-2 text-sm text-muted-foreground">
                  <VehicleStatusBadge status={data.status} /> {data.seats} seats · {LAYOUT_LABELS[data.layout]} · {data.city}
                </div>
              </div>
              <Button asChild variant="outline" size="sm">
                <Link href={`/trips/buses/${data.slug}`} target="_blank">{data.status === "APPROVED" ? "View the page" : "Preview the page"} <ExternalLinkIcon /></Link>
              </Button>
            </div>
            <StatusNote bus={data} />
            {(data.status === "APPROVED" || data.status === "PAUSED") && <BookedDays busId={data.id} />}
            {host.data && crew.data && <BusForm key={data.version} host={host.data} crew={crew.data} bus={data} />}
          </div>
        )}
      </QueryState>
    </div>
  );
}

function StatusNote({ bus }: { bus: OwnedBus }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const act = async (call: () => Promise<OwnedBus>, message: string) => {
    setBusy(true);
    try {
      const saved = await call();
      queryClient.setQueryData(tripKeys.manage(bus.id), saved);
      await queryClient.invalidateQueries({ queryKey: tripKeys.myBuses });
      await refreshTrips();
      toast.success(message);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  const reason = bus.statusReason?.replace(/[.\s]+$/, "") ?? "no reason given";
  switch (bus.status) {
    case "PENDING":
      return <Alert>Waiting for an admin to check it, usually within a day. You can still change anything below.</Alert>;
    case "REJECTED":
      return (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span><span className="font-semibold">Needs changes:</span> {reason}. Fix the details, then send it again.</span>
            <Button size="sm" pending={busy} onClick={() => act(() => tripsApi.resubmit(bus.id), "Sent for approval again")}><SendIcon /> Send again</Button>
          </div>
        </Alert>
      );
    case "SUSPENDED":
      return <Alert variant="error"><span className="font-semibold">Taken down:</span> {reason}. Contact us if you think this is a mistake.</Alert>;
    case "PAUSED":
      return (
        <Alert>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>Paused: travellers can&apos;t find it. Confirmed trips still stand.</span>
            <Button size="sm" pending={busy} onClick={() => act(() => tripsApi.pause(bus.id, false), "Taking trips again")}><PlayIcon /> Resume</Button>
          </div>
        </Alert>
      );
    default:
      return (
        <div className="flex justify-end">
          <Button variant="outline" size="sm" pending={busy} onClick={() => act(() => tripsApi.pause(bus.id, true), "Paused")}>
            <PauseIcon /> Pause trips
          </Button>
        </div>
      );
  }
}

/** The bus's calendar: the days confirmed trips have it. */
function BookedDays({ busId }: { busId: string }) {
  const today = useToday();
  const lastDay = today ? addDays(today, 365) : "";
  const busy = useBusBusy(busId, today ?? "", lastDay, Boolean(today));
  return (
    <section aria-labelledby="booked" className="flex flex-col gap-4 border bg-card p-5 sm:p-6">
      <div className="flex flex-col gap-1">
        <h2 id="booked" className="text-lg font-bold tracking-tight">Booked days</h2>
        <p className="text-sm text-muted-foreground">Days confirmed trips have the bus. <Link href="/account/rentals/trip-requests" className="font-medium text-primary hover:underline">See the trips</Link></p>
      </div>
      {!today || busy.isPending ? <Skeleton className="h-72 max-w-md" /> : busy.isError ? <p className="text-sm text-destructive">{errorMessage(busy.error)}</p> : (
        <div className="max-w-md"><AvailabilityCalendar today={today} lastDay={lastDay} busy={busy.data} /></div>
      )}
    </section>
  );
}
