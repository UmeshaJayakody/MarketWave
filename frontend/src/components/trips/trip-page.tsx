"use client";

import { useQueryClient } from "@tanstack/react-query";
import { BusFrontIcon, CheckIcon, MessageSquareIcon, PencilIcon, PhoneIcon, SearchIcon, StarIcon, UsersIcon, XIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useParams, useRouter } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { chatApi } from "@/lib/chat/api";
import { chatKeys } from "@/lib/chat/cache";
import { formatDays, lkr } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { refreshTrips } from "@/lib/trips/actions";
import { tripsApi } from "@/lib/trips/api";
import { PURPOSE_LABELS, dayCount } from "@/lib/trips/format";
import { tripKeys, useTrip } from "@/lib/trips/hooks";
import { busesHref } from "@/lib/trips/params";
import type { Trip, TripRequest } from "@/lib/trips/types";
import { cn } from "@/lib/utils";
import { uuid } from "@/lib/uuid";
import { RequestStatusBadge, TripBusBadge } from "./parts";
import { TripForm } from "./trip-form";
import { TripCalendar, TripSchedule } from "./trip-schedule";

/** One of the traveller's trips: the buses they asked and their prices, the schedule, and changes. */
export function TripPage() {
  const { id } = useParams<{ id: string }>();
  const query = useTrip(id);
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/trips">My trips</BackLink>
      <QueryState query={query} loading={<Skeleton className="h-96" />}>
        {({ trip, requests }) => <TripDetailView trip={trip} requests={requests} />}
      </QueryState>
    </div>
  );
}

function TripDetailView({ trip, requests }: { trip: Trip; requests: TripRequest[] }) {
  const router = useRouter();
  const queryClient = useQueryClient();
  const today = useToday();
  const [editing, setEditing] = useState(false);
  const booked = requests.find((request) => request.status === "CONFIRMED" || request.status === "COMPLETED");
  const started = today != null && trip.startsOn <= today;
  const open = !trip.cancelled && !started;
  const quotes = requests.filter((request) => request.status === "QUOTED").length;
  const findBuses = busesHref({
    from: trip.startsOn, to: trip.endsOn, seats: trip.groupSize, lat: trip.pickupLatitude, lng: trip.pickupLongitude, radiusKm: 150,
    trip: trip.id,
  });

  return (
    <div className="flex flex-col gap-8">
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div className="flex min-w-0 flex-col gap-2">
          <p className="eyebrow">{PURPOSE_LABELS[trip.purpose]}</p>
          <h2 className="title">{trip.title}</h2>
          <p className="flex flex-wrap items-center gap-x-3 gap-y-1 text-sm text-muted-foreground tabular-nums">
            <span>{formatDays(trip.startsOn, trip.endsOn)} · {dayCount(trip.days)}</span>
            <span className="flex items-center gap-1"><UsersIcon aria-hidden className="size-4" /> {trip.groupSize} people</span>
            {trip.distanceKm > 0 && <span>About {trip.distanceKm} km</span>}
          </p>
          <TripBusBadge status={booked ? booked.status === "COMPLETED" ? "COMPLETED" : "CONFIRMED" : quotes > 0 ? "QUOTED"
            : requests.some((request) => request.status === "REQUESTED") ? "ASKED" : "NONE"} cancelled={trip.cancelled} />
        </div>
        <div className="flex flex-wrap gap-2">
          {open && !booked && <Button asChild><Link href={findBuses}><SearchIcon /> Find a bus</Link></Button>}
          {open && !editing && <Button variant="outline" onClick={() => setEditing(true)}><PencilIcon /> Change the plan</Button>}
          {open && (
            <ConfirmDialog trigger={<Button variant="ghost">Cancel the trip</Button>} title="Cancel this trip?"
              description={booked ? `${booked.busName} is booked for it: we'll tell the operator, and the days are freed.`
                : "Every bus you asked is told you no longer need it."}
              confirmLabel="Cancel trip" destructive
              onConfirm={async () => {
                try {
                  await tripsApi.cancelTrip(trip.id);
                  await queryClient.invalidateQueries({ queryKey: tripKeys.all });
                  await refreshTrips();
                  toast.success("Trip cancelled");
                  router.push("/account/trips");
                } catch (error) {
                  toast.error(errorMessage(error));
                }
              }} />
          )}
        </div>
      </header>

      {trip.cancelled && <Alert>This trip was cancelled.</Alert>}

      {editing ? (
        <div className="flex flex-col gap-3">
          <div className="flex justify-end"><Button variant="ghost" onClick={() => setEditing(false)}>Stop changing</Button></div>
          <TripForm trip={trip} booked={Boolean(booked)} onSaved={() => setEditing(false)} />
        </div>
      ) : (
        <>
          <section aria-labelledby="buses" className="flex flex-col gap-4">
            <h3 id="buses" className="heading">Buses you asked</h3>
            {requests.length === 0 ? (
              <EmptyState icon={<BusFrontIcon />} title="No bus asked yet"
                action={open ? <Button asChild><Link href={findBuses}><SearchIcon /> Find a bus</Link></Button> : undefined}>
                Ask a few buses free on your days: each operator sees your schedule and sends one price for the whole trip.
              </EmptyState>
            ) : (
              <ul aria-label="Requests" className="flex flex-col gap-3">
                {requests.map((request) => <RequestRow key={request.id} request={request} trip={trip} canConfirm={!booked && open} />)}
              </ul>
            )}
          </section>

          <section aria-labelledby="schedule" className="grid gap-8 lg:grid-cols-[minmax(0,1fr)_320px]">
            <div className="flex flex-col gap-4">
              <h3 id="schedule" className="heading">Day by day</h3>
              <TripSchedule trip={trip} />
              {trip.notes && <p className="text-sm"><span className="text-muted-foreground">Notes for operators:</span> {trip.notes}</p>}
            </div>
            <TripCalendar trip={trip} />
          </section>
        </>
      )}
    </div>
  );
}

function RequestRow({ request, trip, canConfirm }: { request: TripRequest; trip: Trip; canConfirm: boolean }) {
  const queryClient = useQueryClient();
  const router = useRouter();
  const today = useToday();
  const [messaging, setMessaging] = useState(false);
  const after = async (message: string) => {
    await queryClient.invalidateQueries({ queryKey: tripKeys.all });
    await refreshTrips();
    toast.success(message);
  };
  const withdrawable = request.status === "REQUESTED" || request.status === "QUOTED"
    || (request.status === "CONFIRMED" && today != null && today < request.startsOn);
  const message = async () => {
    setMessaging(true);
    try {
      const { conversation } = await chatApi.startAboutTripBus(request.busId,
        `About our trip “${trip.title}”, ${formatDays(trip.startsOn, trip.endsOn)}.`, uuid());
      void queryClient.invalidateQueries({ queryKey: chatKeys.all });
      router.push(`/messages/${conversation.id}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setMessaging(false);
    }
  };

  return (
    <li className={cn("flex flex-col gap-4 border bg-card p-4 sm:flex-row", request.status === "QUOTED" && canConfirm && "border-primary")}>
      {request.busImageUrl ? (
        <Image src={request.busImageUrl} alt="" width={128} height={96} unoptimized className="aspect-[4/3] w-full shrink-0 bg-subtle object-cover sm:w-32" />
      ) : (
        <span className="grid aspect-[4/3] w-full shrink-0 place-items-center bg-subtle text-muted-foreground sm:w-32"><BusFrontIcon className="size-7" /></span>
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <p className="flex flex-wrap items-center gap-2">
          <Link href={`/trips/buses/${request.busSlug}`} className="font-semibold hover:text-primary">{request.busName}</Link>
          <RequestStatusBadge status={request.status} />
        </p>
        <p className="text-sm text-muted-foreground">{request.operatorName} · <RelativeTime iso={request.createdAt} prefix="asked " /></p>
        {request.quoteAmount != null && request.status !== "DECLINED" && (
          <p className="text-sm">
            <span className="text-xl font-bold tabular-nums">{lkr(request.quoteAmount)}</span>
            <span className="text-muted-foreground"> for the whole trip</span>
          </p>
        )}
        {request.quoteNote && <p className="text-sm"><span className="text-muted-foreground">Includes:</span> {request.quoteNote}</p>}
        {request.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">The operator said:</span> &ldquo;{request.ownerMessage}&rdquo;</p>}
        {request.status === "REQUESTED" && (
          <p className="text-xs text-muted-foreground">At its rates, about {lkr(request.suggestedPrice)}. The operator sends the real price.</p>
        )}
        <div className="mt-1 flex flex-wrap gap-2">
          {request.status === "QUOTED" && canConfirm && (
            <ConfirmDialog trigger={<Button size="sm"><CheckIcon /> Confirm this price</Button>}
              title={`Book ${request.busName}?`}
              description={`${lkr(request.quoteAmount ?? 0)} for ${formatDays(request.startsOn, request.endsOn)}. You pay the operator directly; the other buses you asked are told you've chosen.`}
              confirmLabel="Book the bus"
              onConfirm={async () => {
                try {
                  await tripsApi.confirm(request.id);
                  await after("Bus booked. We've told the operator.");
                } catch (error) {
                  toast.error(errorMessage(error));
                }
              }} />
          )}
          {request.status === "CONFIRMED" && (
            <Button asChild size="sm" variant="outline"><a href={`tel:${request.operatorPhone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> Call the operator</a></Button>
          )}
          <Button size="sm" variant="outline" pending={messaging} onClick={message}><MessageSquareIcon /> Message</Button>
          {request.reviewable && <ReviewDialog request={request} />}
          {request.reviewId && <span className="flex items-center gap-1 text-sm text-muted-foreground"><StarIcon className="size-4" /> Reviewed</span>}
          {withdrawable && (
            <ConfirmDialog trigger={<Button size="sm" variant="ghost"><XIcon /> {request.status === "CONFIRMED" ? "Call off" : "Withdraw"}</Button>}
              title={request.status === "CONFIRMED" ? "Call off this bus?" : "Withdraw this request?"}
              description={request.status === "CONFIRMED" ? `${request.busName}'s days are freed, and the operator is told.` : "The operator is told you no longer need a price."}
              confirmLabel={request.status === "CONFIRMED" ? "Call off" : "Withdraw"} destructive
              onConfirm={async () => {
                try {
                  await tripsApi.withdraw(request.id);
                  await after(request.status === "CONFIRMED" ? "Bus called off" : "Request withdrawn");
                } catch (error) {
                  toast.error(errorMessage(error));
                }
              }} />
          )}
        </div>
      </div>
    </li>
  );
}

function ReviewDialog({ request }: { request: TripRequest }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [rating, setRating] = useState(0);
  const [hover, setHover] = useState(0);
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (rating < 1) {
      toast.error("Choose from one to five stars");
      return;
    }
    setBusy(true);
    try {
      await tripsApi.review(request.id, rating, String(new FormData(event.currentTarget).get("comment") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: tripKeys.all });
      toast.success("Thanks for your review");
      setOpen(false);
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild><Button size="sm"><StarIcon /> Review</Button></DialogTrigger>
      <DialogContent>
        <DialogTitle>How was {request.busName}?</DialogTitle>
        <DialogDescription>Your review of the bus and its crew shows on the bus&apos;s page and the operator&apos;s.</DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div role="radiogroup" aria-label="Stars" className="flex gap-1" onMouseLeave={() => setHover(0)}>
            {[1, 2, 3, 4, 5].map((star) => (
              <button key={star} type="button" role="radio" aria-checked={rating === star} aria-label={`${star} ${star === 1 ? "star" : "stars"}`}
                onMouseEnter={() => setHover(star)} onClick={() => setRating(star)} className="p-0.5">
                <StarIcon className={cn("size-7 transition-colors", star <= (hover || rating) ? "fill-brand text-brand" : "text-border-strong")} />
              </button>
            ))}
          </div>
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={id}>What was it like? (optional)</Label>
            <Textarea id={id} name="comment" rows={3} maxLength={1000} placeholder="The bus, the driver and conductor, keeping to time" />
          </div>
          <div className="flex justify-end"><Button type="submit" pending={busy}>Post review</Button></div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
