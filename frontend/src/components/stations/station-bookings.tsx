"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarClockIcon, CheckIcon, MailIcon, PhoneIcon, XIcon } from "lucide-react";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { EmptyState } from "@/components/ui/empty-state";
import { Label } from "@/components/ui/label";
import { QueryState } from "@/components/ui/query-state";
import { RelativeTime } from "@/components/ui/relative-time";
import { SegmentedControl } from "@/components/ui/segmented-control";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { stationsApi } from "@/lib/stations/api";
import { formatBookingTime } from "@/lib/stations/format";
import { stationKeys, useStationBookings } from "@/lib/stations/hooks";
import type { Booking } from "@/lib/stations/types";
import { BookingStatusBadge } from "./parts";

type Answer = { booking: Booking; accept: boolean };

/**
 * The owner's bookings from today on: new requests to accept or decline (with a message), and
 * the confirmed ones. "Everything" adds the declined and cancelled.
 */
export function StationBookings({ stationId }: { stationId: string }) {
  const [show, setShow] = useState<"open" | "all">("open");
  const [answer, setAnswer] = useState<Answer | null>(null);
  const query = useStationBookings(stationId, show === "all");

  return (
    <div className="flex flex-col gap-5">
      <div className="flex flex-wrap items-center justify-between gap-3">
        <p className="text-sm text-muted-foreground">Accepted times hold a bay; a time is full when every bay is booked.</p>
        <SegmentedControl label="Show" value={show} onValueChange={setShow}
          segments={[{ value: "open", label: "Upcoming" }, { value: "all", label: "Everything" }]} />
      </div>
      <QueryState query={query} loading={<Skeleton className="h-40" />} isEmpty={(list) => list.length === 0}
        empty={<EmptyState icon={<CalendarClockIcon />} title="No bookings yet">When someone asks for a time, it shows here and we email you.</EmptyState>}>
        {(list) => (
          <ul aria-label="Bookings" className="flex flex-col gap-3">
            {list.map((booking) => (
              <li key={booking.id} className="flex flex-col gap-3 border bg-card p-4 sm:flex-row sm:items-start sm:justify-between">
                <div className="flex min-w-0 flex-col gap-1.5">
                  <p className="flex flex-wrap items-center gap-2">
                    <span className="font-semibold tabular-nums">{formatBookingTime(booking.startsAt)}</span>
                    <BookingStatusBadge status={booking.status} owner />
                  </p>
                  <p className="text-sm">
                    <span className="font-medium">{booking.customerName}</span>
                    {booking.serviceName && <span className="text-muted-foreground"> · {booking.serviceName}</span>}
                  </p>
                  {booking.note && <p className="text-sm text-muted-foreground">&ldquo;{booking.note}&rdquo;</p>}
                  {booking.ownerMessage && <p className="text-sm"><span className="text-muted-foreground">You said:</span> {booking.ownerMessage}</p>}
                  <p className="flex flex-wrap gap-x-4 gap-y-1 text-sm">
                    <a href={`tel:${booking.customerPhone.replace(/[^\d+]/g, "")}`} className="flex items-center gap-1 text-primary hover:underline">
                      <PhoneIcon className="size-3.5" /> {booking.customerPhone}
                    </a>
                    {booking.customerEmail && (
                      <a href={`mailto:${booking.customerEmail}`} className="flex items-center gap-1 text-primary hover:underline">
                        <MailIcon className="size-3.5" /> Email
                      </a>
                    )}
                  </p>
                  <p className="text-xs text-muted-foreground"><RelativeTime iso={booking.createdAt} prefix="Asked " /></p>
                </div>
                {booking.status === "REQUESTED" && (
                  <div className="flex shrink-0 gap-2">
                    <Button size="sm" onClick={() => setAnswer({ booking, accept: true })}><CheckIcon /> Accept</Button>
                    <Button size="sm" variant="outline" onClick={() => setAnswer({ booking, accept: false })}><XIcon /> Decline</Button>
                  </div>
                )}
              </li>
            ))}
          </ul>
        )}
      </QueryState>
      <AnswerDialog stationId={stationId} answer={answer} onClose={() => setAnswer(null)} />
    </div>
  );
}

function AnswerDialog({ stationId, answer, onClose }: { stationId: string; answer: Answer | null; onClose: () => void }) {
  const id = useId();
  const queryClient = useQueryClient();
  const [busy, setBusy] = useState(false);
  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!answer) return;
    const message = String(new FormData(event.currentTarget).get("message") ?? "").trim() || undefined;
    setBusy(true);
    try {
      await (answer.accept ? stationsApi.accept : stationsApi.decline)(stationId, answer.booking.id, message);
      await queryClient.invalidateQueries({ queryKey: ["stations", "bookings", stationId] });
      await queryClient.invalidateQueries({ queryKey: stationKeys.mine });
      toast.success(answer.accept ? "Booking confirmed. We've told the customer." : "Declined. We've told the customer.");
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
        <DialogTitle>{answer?.accept ? "Accept this booking?" : "Decline this booking?"}</DialogTitle>
        <DialogDescription>
          {answer && `${answer.booking.customerName}, ${formatBookingTime(answer.booking.startsAt)}. `}
          {answer?.accept ? "They get a confirmation by email." : "They get your message, so say if another time suits."}
        </DialogDescription>
        <form onSubmit={submit} className="flex flex-col gap-4">
          <div className="flex flex-col gap-1.5">
            <Label htmlFor={id}>Message (optional)</Label>
            <Textarea id={id} name="message" maxLength={500} rows={3}
              placeholder={answer?.accept ? "e.g. Please come 10 minutes early." : "e.g. We're full then. Could you come at 2 PM?"} />
          </div>
          <div className="flex justify-end gap-2">
            <Button variant="ghost" onClick={onClose}>Cancel</Button>
            <Button type="submit" variant={answer?.accept ? "default" : "destructive"} pending={busy}>
              {answer?.accept ? "Accept" : "Decline"}
            </Button>
          </div>
        </form>
      </DialogContent>
    </Dialog>
  );
}
