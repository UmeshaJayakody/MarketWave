"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, ChevronRightIcon, CircleCheckBigIcon, PhoneIcon, SendIcon, UsersIcon, XIcon } from "lucide-react";
import Link from "next/link";
import { useParams } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { FormField, describedBy } from "@/components/ui/form-field";
import { BlockHeading } from "@/components/ui/headings";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { formatDays, lkr } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { refreshTrips } from "@/lib/trips/actions";
import { tripsApi } from "@/lib/trips/api";
import { PURPOSE_LABELS, dayCount, tripDays } from "@/lib/trips/format";
import { tripKeys, useTripInbox, useTripRequest } from "@/lib/trips/hooks";
import type { Trip, TripRequest } from "@/lib/trips/types";
import { RequestStatusBadge } from "./parts";
import { TripCalendar, TripSchedule } from "./trip-schedule";

/** Trip requests for the operator's buses: open each to see the schedule and send a price. */
export function TripRequests() {
  const [show, setShow] = useState<"open" | "all">("open");
  const query = useTripInbox(show === "all");
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Trip requests" description="Travellers send their whole schedule. Send one price for the trip; when they confirm, the days are yours."
        actions={<SegmentedControl label="Show" value={show} onValueChange={setShow}
          segments={[{ value: "open", label: "Upcoming" }, { value: "all", label: "Everything" }]} />} />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={<EmptyState icon={<CalendarClockIcon />} title="No trip requests yet">When a traveller asks one of your buses, it shows here and we email you.</EmptyState>}>
        {(list) => <ul aria-label="Trip requests" className="flex flex-col gap-3">{list.map((request) => <InboxRow key={request.id} request={request} />)}</ul>}
      </QueryState>
    </div>
  );
}

function InboxRow({ request }: { request: TripRequest }) {
  return (
    <li>
      <Link href={`/account/rentals/trip-requests/${request.id}`} className="flex items-center gap-4 border bg-card p-4 transition-colors hover:border-foreground">
        <span className="flex min-w-0 flex-1 flex-col gap-1">
          <span className="flex flex-wrap items-center gap-2">
            <span className="font-semibold">{formatDays(request.startsOn, request.endsOn)}</span>
            <RequestStatusBadge status={request.status} operator />
          </span>
          <span className="text-sm"><span className="font-medium">{request.tripTitle}</span>
            <span className="text-muted-foreground"> · {request.travellerName} · {request.groupSize} people · about {request.distanceKm} km</span></span>
          <span className="text-sm text-muted-foreground">
            {request.busName}{request.quoteAmount != null && <> · your price <span className="font-medium text-foreground tabular-nums">{lkr(request.quoteAmount)}</span></>}
          </span>
          <span className="text-xs text-muted-foreground"><RelativeTime iso={request.createdAt} prefix="Asked " /></span>
        </span>
        <ChevronRightIcon aria-hidden className="size-5 shrink-0 text-muted-foreground" />
      </Link>
    </li>
  );
}

/** One request: the traveller's whole trip, and the price (or a no). */
export function TripRequestPage() {
  const { id } = useParams<{ id: string }>();
  const query = useTripRequest(id);
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals/trip-requests">Trip requests</BackLink>
      <QueryState query={query} loading={<Skeleton className="h-96" />}>
        {({ request, trip }) => <RequestDetailView request={request} trip={trip} />}
      </QueryState>
    </div>
  );
}

function RequestDetailView({ request, trip }: { request: TripRequest; trip: Trip }) {
  const queryClient = useQueryClient();
  const today = useToday();
  const answerable = (request.status === "REQUESTED" || request.status === "QUOTED") && !trip.cancelled;
  const days = tripDays(request.startsOn, request.endsOn).length;
  return (
    <div className="flex flex-col gap-8">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div className="flex min-w-0 flex-col gap-2">
          <p className="eyebrow">{PURPOSE_LABELS[trip.purpose]} · for {request.busName}</p>
          <h2 className="title">{trip.title}</h2>
          <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground tabular-nums">
            <span>{formatDays(request.startsOn, request.endsOn)} · {dayCount(days)}</span>
            <span className="flex items-center gap-1"><UsersIcon aria-hidden className="size-4" /> {request.groupSize} people</span>
            <span>About {request.distanceKm} km</span>
          </p>
          <RequestStatusBadge status={request.status} operator />
        </div>
        <div className="flex flex-col items-start gap-1 text-sm sm:items-end">
          <span className="font-semibold">{request.travellerName}</span>
          <a href={`tel:${request.travellerPhone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline">
            <PhoneIcon className="size-3.5" /> {request.travellerPhone}
          </a>
          <span className="text-xs text-muted-foreground"><RelativeTime iso={request.createdAt} prefix="Asked " /></span>
        </div>
      </header>

      {trip.cancelled && <Alert>The traveller cancelled this trip.</Alert>}
      {request.message && <p className="border-l-2 border-brand bg-subtle px-4 py-3 text-sm">&ldquo;{request.message}&rdquo;</p>}

      <section aria-labelledby="answer" className="flex flex-col gap-4 border bg-card p-5 sm:p-6">
        <h3 id="answer" className="text-lg font-bold tracking-tight">{answerable ? "Your price" : "Where it stands"}</h3>
        {request.quoteAmount != null && (
          <p className="text-sm">You quoted <span className="text-lg font-bold tabular-nums">{lkr(request.quoteAmount)}</span>
            {request.quoteNote && <span className="text-muted-foreground">, including {request.quoteNote}</span>}</p>
        )}
        {request.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">You said:</span> {request.ownerMessage}</p>}
        {answerable ? <QuoteForm request={request} /> : (
          <p className="text-sm text-muted-foreground">
            {request.status === "CONFIRMED" ? "Confirmed: these days are booked on the bus's calendar."
              : request.status === "COMPLETED" ? "Done. The traveller has been asked for a review."
              : request.status === "DECLINED" ? "You declined it." : "The traveller withdrew it."}
          </p>
        )}
        {request.status === "CONFIRMED" && today != null && request.startsOn <= today && (
          <ConfirmDialog trigger={<Button className="w-fit" variant="outline"><CircleCheckBigIcon /> Mark the trip done</Button>}
            title="Is the trip over?" description="We'll ask the traveller to review the bus and its crew." confirmLabel="Mark done"
            onConfirm={async () => {
              try {
                await tripsApi.complete(request.id);
                await queryClient.invalidateQueries({ queryKey: tripKeys.all });
                toast.success("Marked done");
              } catch (error) {
                toast.error(errorMessage(error));
              }
            }} />
        )}
      </section>

      <section aria-labelledby="schedule" className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_320px]">
        <div className="flex flex-col gap-4">
          <h3 id="schedule" className="heading">Their schedule</h3>
          <TripSchedule trip={trip} />
          {trip.notes && <p className="text-sm"><span className="text-muted-foreground">Notes:</span> {trip.notes}</p>}
        </div>
        <TripCalendar trip={trip} />
      </section>
    </div>
  );
}

function QuoteForm({ request }: { request: TripRequest }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [error, setError] = useState<string | undefined>();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const amount = Number(String(data.get("amount") ?? "").replace(/[,\s]/g, ""));
    if (!(amount > 0)) {
      setError("Enter the price for the whole trip");
      return;
    }
    setError(undefined);
    setBusy(true);
    try {
      await tripsApi.quote(request.id, amount, String(data.get("note") ?? "").trim() || undefined,
        String(data.get("message") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: tripKeys.all });
      await refreshTrips();
      toast.success(request.status === "QUOTED" ? "Price changed. We've told the traveller." : "Price sent. We've told the traveller.");
    } catch (failure) {
      toast.error(errorMessage(failure));
    } finally {
      setBusy(false);
    }
  };
  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <FormField id={`${id}-amount`} label="Price for the whole trip (Rs)" error={error}
          hint={`At your rates, ${lkr(request.suggestedPrice)} for these days and about ${request.distanceKm} km.`}>
          <Input {...describedBy(`${id}-amount`, error)} name="amount" inputMode="numeric" defaultValue={request.quoteAmount ?? request.suggestedPrice} />
        </FormField>
        <FormField id={`${id}-note`} label="What it includes (optional)">
          <Input {...describedBy(`${id}-note`)} name="note" maxLength={1000} defaultValue={request.quoteNote ?? ""}
            placeholder="Fuel, tolls and the crew's rooms" />
        </FormField>
      </div>
      <FormField id={`${id}-message`} label="Message (optional)">
        <Textarea id={`${id}-message`} name="message" rows={2} maxLength={500} defaultValue={request.ownerMessage ?? ""}
          placeholder="e.g. We can leave at 5 AM to beat the traffic." />
      </FormField>
      <div className="flex flex-wrap gap-2">
        <Button type="submit" pending={busy}><SendIcon /> {request.status === "QUOTED" ? "Change the price" : "Send the price"}</Button>
        <DeclineDialog request={request} />
      </div>
    </form>
  );
}

function DeclineDialog({ request }: { request: TripRequest }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setBusy(true);
    try {
      await tripsApi.decline(request.id, String(new FormData(event.currentTarget).get("message") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: tripKeys.all });
      toast.success("Declined. We've told the traveller.");
      setOpen(false);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild><Button variant="outline"><XIcon /> Can&apos;t take it</Button></DialogTrigger>
      <DialogContent>
        <DialogTitle>Decline this trip?</DialogTitle>
        <DialogDescription>{request.travellerName} gets your message, so say if other days suit.</DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={id}>Message (optional)</Label>
            <Textarea id={id} name="message" rows={3} maxLength={500} placeholder="e.g. The bus is booked that week. The week after is free." />
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={() => setOpen(false)}>Cancel</Button>
            <Button type="submit" variant="destructive" pending={busy}>Decline</Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
