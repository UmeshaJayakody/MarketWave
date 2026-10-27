"use client";

import { useQueryClient } from "@tanstack/react-query";
import { BanknoteIcon, CalendarClockIcon, CheckIcon, CircleCheckBigIcon, MailIcon, PhoneIcon, XIcon } from "lucide-react";
import Link from "next/link";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { BackLink } from "@/components/ui/back-link";
import { Button } from "@/components/ui/button";
import { ConfirmDialog } from "@/components/ui/confirm-dialog";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { BlockHeading } from "@/components/ui/headings";
import { Input } from "@/components/ui/input";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { refreshRentals } from "@/lib/rentals/actions";
import { rentalsApi } from "@/lib/rentals/api";
import { formatDate, formatDays, formatTime, lkr } from "@/lib/rentals/format";
import { useHosting, useToday } from "@/lib/rentals/hooks";
import type { Booking } from "@/lib/rentals/types";
import { RentalStatusBadge } from "./parts";

type Answer = { booking: Booking; accept: boolean };

/** Requests and bookings for the owner's vehicles: answer them, record deposits, and mark rentals done. */
export function RentalRequests() {
  const [show, setShow] = useState<"open" | "all">("open");
  const [answer, setAnswer] = useState<Answer | null>(null);
  const [deposit, setDeposit] = useState<Booking | null>(null);
  const query = useHosting(show === "all");
  return (
    <div className="flex flex-col gap-6">
      <BackLink href="/account/rentals">Rent out your vehicles</BackLink>
      <BlockHeading title="Rental requests" description="Accept a request to promise those days; a day is never given to two renters."
        actions={<SegmentedControl label="Show" value={show} onValueChange={setShow}
          segments={[{ value: "open", label: "Upcoming" }, { value: "all", label: "Everything" }]} />} />
      <QueryState query={query} loading={<Skeleton className="h-48" />} isEmpty={(list) => list.length === 0}
        empty={<EmptyState icon={<CalendarClockIcon />} title="No requests yet">When someone asks for your vehicle, it shows here and we email you.</EmptyState>}>
        {(list) => (
          <ul aria-label="Requests" className="flex flex-col gap-3">
            {list.map((booking) => <Row key={booking.id} booking={booking} onAnswer={setAnswer} onDeposit={setDeposit} />)}
          </ul>
        )}
      </QueryState>
      <AnswerDialog answer={answer} onClose={() => setAnswer(null)} />
      <DepositDialog booking={deposit} onClose={() => setDeposit(null)} />
    </div>
  );
}

function Row({ booking, onAnswer, onDeposit }: { booking: Booking; onAnswer: (answer: Answer) => void; onDeposit: (booking: Booking) => void }) {
  const queryClient = useQueryClient();
  const today = useToday();
  const started = today != null && booking.startsOn <= today;
  return (
    <li className="flex flex-col gap-3 border bg-card p-4 sm:flex-row sm:items-start sm:justify-between">
      <div className="flex min-w-0 flex-col gap-1.5">
        <p className="flex flex-wrap items-center gap-2">
          <span className="font-semibold">{formatDays(booking.startsOn, booking.endsOn)}</span>
          <RentalStatusBadge status={booking.status} owner />
        </p>
        <p className="text-sm">
          <Link href={`/rentals/${booking.vehicleSlug}`} className="font-medium hover:text-primary">{booking.vehicleTitle}</Link>
          <span className="text-muted-foreground"> · {booking.days} {booking.days === 1 ? "day" : "days"} · {booking.withDriver ? "with your driver" : "self-drive"}</span>
        </p>
        <p className="text-sm"><span className="font-medium">{booking.renterName}</span>
          <span className="text-muted-foreground"> · pickup {formatTime(booking.pickupTime)}, return {formatTime(booking.returnTime)}
            {booking.pickupPlace && <> · {booking.pickupPlace}</>}</span></p>
        {booking.message && <p className="text-sm text-muted-foreground">&ldquo;{booking.message}&rdquo;</p>}
        <p className="text-sm tabular-nums">
          Total <span className="font-semibold">{lkr(booking.total)}</span>
          {booking.deposit != null && booking.deposit > 0 && <span className="text-muted-foreground"> · deposit {lkr(booking.deposit)}</span>}
          {booking.depositPaid != null && <span className="text-success"> · deposit of {lkr(booking.depositPaid)} paid {booking.depositPaidOn && formatDate(booking.depositPaidOn)}</span>}
        </p>
        {booking.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">You said:</span> {booking.ownerMessage}</p>}
        <p className="flex flex-wrap gap-x-4 gap-y-1 text-sm">
          <a href={`tel:${booking.renterPhone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline">
            <PhoneIcon className="size-3.5" /> {booking.renterPhone}
          </a>
          {booking.renterEmail && (
            <a href={`mailto:${booking.renterEmail}`} className="flex items-center gap-1 text-primary hover:underline"><MailIcon className="size-3.5" /> Email</a>
          )}
        </p>
        <p className="text-xs text-muted-foreground"><RelativeTime iso={booking.createdAt} prefix="Asked " /></p>
      </div>
      <div className="flex shrink-0 flex-wrap gap-2 sm:flex-col">
        {booking.status === "REQUESTED" && (
          <>
            <Button size="sm" onClick={() => onAnswer({ booking, accept: true })}><CheckIcon /> Accept</Button>
            <Button size="sm" variant="outline" onClick={() => onAnswer({ booking, accept: false })}><XIcon /> Decline</Button>
          </>
        )}
        {(booking.status === "ACCEPTED" || booking.status === "COMPLETED") && booking.depositPaid == null && (
          <Button size="sm" variant="outline" onClick={() => onDeposit(booking)}><BanknoteIcon /> Record deposit</Button>
        )}
        {booking.status === "ACCEPTED" && started && (
          <ConfirmDialog trigger={<Button size="sm" variant="outline"><CircleCheckBigIcon /> Mark returned</Button>}
            title="Is the vehicle back?" description="The rental is done, and we'll ask the renter for a review." confirmLabel="Mark returned"
            onConfirm={async () => {
              try {
                await rentalsApi.complete(booking.id);
                await queryClient.invalidateQueries({ queryKey: ["rentals", "bookings", "hosting"] });
                toast.success("Marked returned");
              } catch (error) {
                toast.error(errorMessage(error));
              }
            }} />
        )}
      </div>
    </li>
  );
}

function AnswerDialog({ answer, onClose }: { answer: Answer | null; onClose: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!answer) return;
    const message = String(new FormData(event.currentTarget).get("message") ?? "").trim() || undefined;
    setBusy(true);
    try {
      await (answer.accept ? rentalsApi.accept : rentalsApi.decline)(answer.booking.id, message);
      await queryClient.invalidateQueries({ queryKey: ["rentals", "bookings", "hosting"] });
      await queryClient.invalidateQueries({ queryKey: ["rentals", "vehicles", "mine"] });
      await refreshRentals();
      toast.success(answer.accept ? "Rental confirmed. We've told the renter." : "Declined. We've told the renter.");
      onClose();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Dialog open={answer != null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogTitle>{answer?.accept ? "Accept this request?" : "Decline this request?"}</DialogTitle>
        <DialogDescription>
          {answer && `${answer.booking.renterName}, ${formatDays(answer.booking.startsOn, answer.booking.endsOn)}. `}
          {answer?.accept ? "Those days become theirs, and they get a confirmation by email." : "They get your message, so say if other days suit."}
        </DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={id}>Message (optional)</Label>
            <Textarea id={id} name="message" rows={3} maxLength={500}
              placeholder={answer?.accept ? "e.g. Please bring your licence and the deposit in cash." : "e.g. It's taken that week. Is the week after good?"} />
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={onClose}>Cancel</Button>
            <Button type="submit" variant={answer?.accept ? "default" : "destructive"} pending={busy}>{answer?.accept ? "Accept" : "Decline"}</Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}

function DepositDialog({ booking, onClose }: { booking: Booking | null; onClose: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const today = useToday();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!booking) return;
    const data = new FormData(event.currentTarget);
    setBusy(true);
    try {
      await rentalsApi.deposit(booking.id, Number(data.get("amount")), String(data.get("reference") ?? "").trim() || undefined,
        String(data.get("paidOn")));
      await queryClient.invalidateQueries({ queryKey: ["rentals", "bookings", "hosting"] });
      toast.success("Deposit recorded. We've sent the renter a note of it.");
      onClose();
    } catch (error) {
      toast.error(errorMessage(error));
    } finally {
      setBusy(false);
    }
  };
  return (
    <Dialog open={booking != null} onOpenChange={(open) => !open && onClose()}>
      <DialogContent>
        <DialogTitle>Record the deposit</DialogTitle>
        <DialogDescription>Note what the renter paid you; they get a note of it.</DialogDescription>
        {booking && (
          <form onSubmit={submit} className="flex flex-col gap-4">
            <div className="grid grid-cols-2 gap-3">
              <div className="flex flex-col gap-1.5">
                <Label htmlFor={`${id}-amount`}>Amount (Rs)</Label>
                <Input id={`${id}-amount`} name="amount" inputMode="numeric" defaultValue={booking.deposit ?? ""} required />
              </div>
              <div className="flex flex-col gap-1.5">
                <Label htmlFor={`${id}-paid`}>Paid on</Label>
                <Input id={`${id}-paid`} name="paidOn" type="date" max={today ?? undefined} defaultValue={today ?? undefined} required />
              </div>
            </div>
            <div className="flex flex-col gap-1.5">
              <Label htmlFor={`${id}-ref`}>Reference (optional)</Label>
              <Input id={`${id}-ref`} name="reference" maxLength={60} placeholder="Cash, or the bank transfer reference" />
            </div>
            <div className="flex justify-end gap-2">
              <Button variant="ghost" onClick={onClose}>Cancel</Button>
              <Button type="submit" pending={busy}>Record deposit</Button>
            </div>
          </form>
        )}
      </DialogContent>
    </Dialog>
  );
}
