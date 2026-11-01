"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, CarFrontIcon, ChevronRightIcon, ExternalLinkIcon, PauseIcon, PlayIcon, PlusIcon, SendIcon, Trash2Icon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { CtaPanel, EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { errorMessage } from "@/lib/api/problem";
import { refreshRentals } from "@/lib/rentals/actions";
import { rentalsApi } from "@/lib/rentals/api";
import { CATEGORY_LABELS, formatDays, lkr } from "@/lib/rentals/format";
import { rentalKeys, useBlocks, useManagedVehicle, useMyHost, useMyVehicles, useToday } from "@/lib/rentals/hooks";
import type { OwnedVehicle, VehicleSummary } from "@/lib/rentals/types";
import { RatingLine } from "@/components/stations/parts";
import { HostForm } from "./host-form";
import { OperatorBuses } from "@/components/trips/operator-area";
import { CATEGORY_ICONS, VehicleStatusBadge } from "./parts";
import { VehicleForm } from "./vehicle-form";

/** The owner's rentals: their profile, their vehicles, and new requests. First, the profile. */
export function RentOutDashboard() {
  const host = useMyHost();
  const vehicles = useMyVehicles();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="Rent out your vehicles"
        description="List cars, vans or buses for rent, with or without your driver, and buses for group trips with their crew."
        actions={host.data ? (
          <div className="flex flex-wrap gap-2">
            <Button asChild variant="outline"><Link href="/account/rentals/requests"><CalendarClockIcon /> Requests</Link></Button>
            <Button asChild><Link href="/account/rentals/vehicles/new"><PlusIcon /> Add a vehicle</Link></Button>
          </div>
        ) : undefined} />
      <QueryState query={host} loading={<Skeleton className="h-40" />}>
        {(profile) => !profile ? (
          <div className="flex flex-col gap-4">
            <CtaPanel eyebrow="Step 1 of 2" title="Your rental profile"
              action={<span className="text-sm text-muted-foreground">Then add your vehicles.</span>}>
              Renters see who they&apos;re renting from beside every vehicle: your name or business, how to reach you, and where they collect.
            </CtaPanel>
            <HostForm host={null} />
          </div>
        ) : (
          <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-center justify-between gap-4 border bg-card p-4">
              <div className="flex items-center gap-3">
                {profile.logoUrl ? <Image src={profile.logoUrl} alt="" width={48} height={48} unoptimized className="size-12 border object-contain" />
                  : <span className="grid size-12 place-items-center border bg-subtle text-muted-foreground"><CarFrontIcon className="size-5" /></span>}
                <div>
                  <p className="font-semibold">{profile.name}</p>
                  <RatingLine average={profile.ratingAverage} count={profile.ratingCount} />
                </div>
              </div>
              <div className="flex flex-wrap gap-2">
                <Button asChild variant="ghost" size="sm"><Link href={`/rentals/owners/${profile.slug}`} target="_blank">Your page <ExternalLinkIcon /></Link></Button>
                <Button asChild variant="outline" size="sm"><Link href="/account/rentals/profile">Edit profile</Link></Button>
              </div>
            </div>
            <QueryState query={vehicles} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
              empty={
                <EmptyState icon={<CarFrontIcon />} title="No vehicles yet"
                  action={<Button asChild><Link href="/account/rentals/vehicles/new"><PlusIcon /> Add a vehicle</Link></Button>}>
                  Add your first vehicle: an admin checks it once, and then renters can find it.
                </EmptyState>
              }>
              {(list) => <ul aria-label="Your vehicles" className="flex flex-col gap-3">{list.map((vehicle) => <VehicleRow key={vehicle.id} vehicle={vehicle} />)}</ul>}
            </QueryState>
            <OperatorBuses />
          </div>
        )}
      </QueryState>
    </div>
  );
}

function VehicleRow({ vehicle }: { vehicle: VehicleSummary }) {
  const Icon = CATEGORY_ICONS[vehicle.category];
  return (
    <li>
      <Link href={`/account/rentals/vehicles/${vehicle.id}`} className="flex items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        {vehicle.imageUrl ? <Image src={vehicle.imageUrl} alt="" width={96} height={72} unoptimized className="h-[72px] w-24 shrink-0 bg-subtle object-cover" />
          : <span className="grid h-[72px] w-24 shrink-0 place-items-center bg-subtle text-muted-foreground"><Icon className="size-6" /></span>}
        <span className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="flex flex-wrap items-center gap-2"><span className="font-semibold">{vehicle.title}</span><VehicleStatusBadge status={vehicle.status} /></span>
          <span className="text-sm text-muted-foreground">{CATEGORY_LABELS[vehicle.category]} · {lkr(vehicle.dailyRate)} a day</span>
          {vehicle.statusReason && (vehicle.status === "REJECTED" || vehicle.status === "SUSPENDED") && (
            <span className="text-sm text-destructive">Reason: {vehicle.statusReason}</span>
          )}
          {vehicle.waitingRequests > 0 && (
            <span className="flex items-center gap-1 text-xs font-semibold text-primary">
              <CalendarClockIcon className="size-3.5" /> {vehicle.waitingRequests} new {vehicle.waitingRequests === 1 ? "request" : "requests"}
            </span>
          )}
        </span>
        <ChevronRightIcon aria-hidden className="size-5 shrink-0 text-muted-foreground" />
      </Link>
    </li>
  );
}

/** The owner's profile, to change. */
export function RentalProfilePage() {
  const host = useMyHost();
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Your rental profile" description="Renters see it beside every vehicle and on your page." />
      <QueryState query={host} loading={<Skeleton className="h-96" />}>
        {(profile) => <HostForm key={profile?.version ?? "new"} host={profile} />}
      </QueryState>
    </div>
  );
}

/** A new vehicle: the owner needs their profile first. */
export function NewVehiclePage() {
  const host = useMyHost();
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Add a vehicle" description="Free. An admin checks it once, usually within a day; after that your changes go live straight away." />
      <QueryState query={host} loading={<Skeleton className="h-96" />}>
        {(profile) => profile ? <VehicleForm host={profile} /> : (
          <Alert>Set up your rental profile first. <Link href="/account/rentals" className="font-medium underline">Make it now</Link></Alert>
        )}
      </QueryState>
    </div>
  );
}

/** One vehicle: where it stands, pause or send again, the days kept back, and its details. */
export function ManageVehiclePage() {
  const { id } = useParams<{ id: string }>();
  const vehicle = useManagedVehicle(id);
  const host = useMyHost();
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <QueryState query={vehicle} loading={<Skeleton className="h-96" />}>
        {(data) => (
          <div className="flex flex-col gap-6">
            <div className="flex flex-wrap items-start justify-between gap-3">
              <div className="flex flex-col gap-1.5">
                <h2 className="heading">{data.title}</h2>
                <div className="flex items-center gap-2 text-sm text-muted-foreground"><VehicleStatusBadge status={data.status} /> {data.city}</div>
              </div>
              <Button asChild variant="outline" size="sm">
                <Link href={`/rentals/${data.slug}`} target="_blank">{data.status === "APPROVED" ? "View the page" : "Preview the page"} <ExternalLinkIcon /></Link>
              </Button>
            </div>
            <StatusNote vehicle={data} />
            {(data.status === "APPROVED" || data.status === "PAUSED") && <BlockedDays vehicleId={data.id} />}
            {host.data && <VehicleForm key={data.version} host={host.data} vehicle={data} />}
          </div>
        )}
      </QueryState>
    </div>
  );
}

function StatusNote({ vehicle }: { vehicle: OwnedVehicle }) {
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const act = async (call: () => Promise<OwnedVehicle>, message: string) => {
    setBusy(true);
    try {
      const saved = await call();
      queryClient.setQueryData(rentalKeys.manage(vehicle.id), saved);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.myVehicles });
      await refreshRentals();
      toast.success(message);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  const reason = vehicle.statusReason?.replace(/[.\s]+$/, "") ?? "no reason given";
  switch (vehicle.status) {
    case "PENDING":
      return <Alert>Waiting for an admin to check it, usually within a day. You can still change anything below.</Alert>;
    case "REJECTED":
      return (
        <Alert variant="error">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span><span className="font-semibold">Needs changes:</span> {reason}. Fix the details, then send it again.</span>
            <Button size="sm" pending={busy} onClick={() => act(() => rentalsApi.resubmit(vehicle.id), "Sent for approval again")}>
              <SendIcon /> Send again
            </Button>
          </div>
        </Alert>
      );
    case "SUSPENDED":
      return <Alert variant="error"><span className="font-semibold">Taken down:</span> {reason}. Contact us if you think this is a mistake.</Alert>;
    case "PAUSED":
      return (
        <Alert>
          <div className="flex flex-wrap items-center justify-between gap-3">
            <span>Paused: renters can&apos;t find it. Accepted bookings still stand.</span>
            <Button size="sm" pending={busy} onClick={() => act(() => rentalsApi.pause(vehicle.id, false), "Back up for rent")}><PlayIcon /> Resume</Button>
          </div>
        </Alert>
      );
    default:
      return (
        <div className="flex justify-end">
          <Button variant="outline" size="sm" pending={busy} onClick={() => act(() => rentalsApi.pause(vehicle.id, true), "Paused")}>
            <PauseIcon /> Pause rentals
          </Button>
        </div>
      );
  }
}

/** Days the owner keeps the vehicle back (servicing, their own use): renters can't ask for them. */
function BlockedDays({ vehicleId }: { vehicleId: string }) {
  const id = useId();
  const queryClient = useQueryClient();
  const blocks = useBlocks(vehicleId);
  const today = useToday();
  const [busy, setBusy] = useState(false);

  const add = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const form = event.currentTarget;
    const data = new FormData(form);
    const from = String(data.get("from") ?? "");
    const to = String(data.get("to") ?? "") || from;
    if (!from) return;
    setBusy(true);
    try {
      await rentalsApi.block(vehicleId, from, to, String(data.get("note") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.blocks(vehicleId) });
      await refreshRentals();
      form.reset();
      toast.success("Days kept back");
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };

  const remove = async (blockId: string) => {
    try {
      await rentalsApi.unblock(vehicleId, blockId);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.blocks(vehicleId) });
      await refreshRentals();
    } catch (error) {
      toast.error(errorMessage(error));
    }
  };

  return (
    <section aria-labelledby={`${id}-title`} className="flex flex-col gap-4 border bg-card p-5 sm:p-6">
      <div className="flex flex-col gap-1">
        <h2 id={`${id}-title`} className="text-lg font-bold tracking-tight">Days you keep it back</h2>
        <p className="text-sm text-muted-foreground">Servicing, or when you need it yourself. Renters can&apos;t ask for these days.</p>
      </div>
      <QueryState query={blocks} loading={<Skeleton className="h-12" />}>
        {(list) => list.length === 0 ? <p className="text-sm text-muted-foreground">None.</p> : (
          <ul className="flex flex-col">
            {list.map((block) => (
              <li key={block.id} className="flex items-center justify-between gap-3 border-b py-2 last:border-b-0 text-sm">
                <span><span className="font-medium">{formatDays(block.startsOn, block.endsOn)}</span>{block.note && <span className="text-muted-foreground"> · {block.note}</span>}</span>
                <Button variant="ghost" size="icon" aria-label={`Free ${formatDays(block.startsOn, block.endsOn)} again`} onClick={() => remove(block.id)}>
                  <Trash2Icon />
                </Button>
              </li>
            ))}
          </ul>
        )}
      </QueryState>
      <form onSubmit={add} className="grid gap-3 sm:grid-cols-[1fr_1fr_2fr_auto] sm:items-end">
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={`${id}-from`}>From</Label>
          <Input id={`${id}-from`} name="from" type="date" min={today ?? undefined} required />
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={`${id}-to`}>To</Label>
          <Input id={`${id}-to`} name="to" type="date" min={today ?? undefined} />
        </div>
        <div className="flex flex-col gap-1.5">
          <Label htmlFor={`${id}-note`}>Why (only you see it)</Label>
          <Input id={`${id}-note`} name="note" maxLength={200} placeholder="Servicing" />
        </div>
        <Button type="submit" variant="outline" pending={busy}>Keep back</Button>
      </form>
    </section>
  );
}
