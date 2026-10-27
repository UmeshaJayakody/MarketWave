"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CarFrontIcon, PhoneIcon, StarIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { rentalsApi } from "@/lib/rentals/api";
import { formatDate, formatDays, formatTime, lkr } from "@/lib/rentals/format";
import { rentalKeys, useMyRentals, useToday } from "@/lib/rentals/hooks";
import type { Booking } from "@/lib/rentals/types";
import { cn } from "@/lib/utils";
import { RentalStatusBadge } from "./parts";

/** The vehicles the signed-in person asked to rent, newest first, with the owner's answers. */
export function MyRentals() {
  const query = useMyRentals();
  return (
    <div className="flex flex-col gap-6">
      <BlockHeading title="My rentals" description="Vehicles you've asked to rent. The owner confirms each request; you pay them directly." />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={
          <EmptyState icon={<CarFrontIcon />} title="No rentals yet"
            action={<Button asChild variant="outline"><Link href="/rentals">Find a vehicle to rent</Link></Button>}>
            Find a car, van or bus, pick your days, and the owner confirms.
          </EmptyState>
        }>
        {(list) => <ul aria-label="Rentals" className="flex flex-col gap-3">{list.map((booking) => <Row key={booking.id} booking={booking} />)}</ul>}
      </QueryState>
    </div>
  );
}

function Row({ booking }: { booking: Booking }) {
  const queryClient = useQueryClient();
  const today = useToday();
  const cancellable = today != null && today < booking.startsOn && (booking.status === "REQUESTED" || booking.status === "ACCEPTED");
  return (
    <li className="flex flex-col gap-4 border bg-card p-4 sm:flex-row">
      {booking.vehicleImageUrl ? (
        <Image src={booking.vehicleImageUrl} alt="" width={128} height={96} unoptimized className="aspect-[4/3] w-full shrink-0 bg-subtle object-cover sm:w-32" />
      ) : (
        <span className="grid aspect-[4/3] w-full shrink-0 place-items-center bg-subtle text-muted-foreground sm:w-32"><CarFrontIcon className="size-7" /></span>
      )}
      <div className="flex min-w-0 flex-1 flex-col gap-1.5">
        <p className="flex flex-wrap items-center gap-2">
          <Link href={`/rentals/${booking.vehicleSlug}`} className="font-semibold hover:text-primary">{booking.vehicleTitle}</Link>
          <RentalStatusBadge status={booking.status} />
        </p>
        <p className="text-sm tabular-nums">
          {formatDays(booking.startsOn, booking.endsOn)} · pickup {formatTime(booking.pickupTime)}, return {formatTime(booking.returnTime)}
        </p>
        <p className="text-sm text-muted-foreground">
          {booking.hostName} · {booking.withDriver ? "with the owner's driver" : "you drive"} · <span className="font-medium text-foreground tabular-nums">{lkr(booking.total)}</span>
          {booking.deposit != null && booking.deposit > 0 && <> + {lkr(booking.deposit)} deposit</>}
        </p>
        {booking.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">The owner said:</span> &ldquo;{booking.ownerMessage}&rdquo;</p>}
        {booking.depositPaid != null && (
          <p className="text-sm text-success">Deposit of {lkr(booking.depositPaid)} recorded{booking.depositPaidOn && `, paid ${formatDate(booking.depositPaidOn)}`}.</p>
        )}
        <div className="mt-1 flex flex-wrap gap-2">
          {booking.status === "ACCEPTED" && (
            <Button asChild size="sm" variant="outline"><a href={`tel:${booking.hostPhone.replace(/[^\d+]/g, "")}`}><PhoneIcon /> Call the owner</a></Button>
          )}
          {booking.reviewable && <ReviewDialog booking={booking} />}
          {booking.reviewId && <span className="flex items-center gap-1 text-sm text-muted-foreground"><StarIcon className="size-4" /> Reviewed</span>}
          {cancellable && (
            <ConfirmDialog trigger={<Button size="sm" variant="ghost">Cancel</Button>}
              title="Cancel this rental?" description={`${booking.vehicleTitle}, ${formatDays(booking.startsOn, booking.endsOn)}. We'll tell the owner.`}
              confirmLabel="Cancel rental" destructive
              onConfirm={async () => {
                try {
                  await rentalsApi.cancel(booking.id);
                  await queryClient.invalidateQueries({ queryKey: rentalKeys.myBookings });
                  toast.success("Rental cancelled");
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

function ReviewDialog({ booking }: { booking: Booking }) {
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
      await rentalsApi.review(booking.id, rating, String(new FormData(event.currentTarget).get("comment") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: rentalKeys.myBookings });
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
        <DialogTitle>How was {booking.vehicleTitle}?</DialogTitle>
        <DialogDescription>Your review shows on the vehicle and the owner&apos;s page.</DialogDescription>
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
            <Textarea id={id} name="comment" rows={3} maxLength={1000} placeholder="The vehicle, the owner, pickup and return" />
          </div>
          <div className="flex justify-end"><Button type="submit" pending={busy}>Post review</Button></div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
