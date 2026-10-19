"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarCheckIcon, CalendarPlusIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useRef, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { Dialog, DialogContent, DialogDescription, DialogTitle } from "@/components/ui/dialog";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { useSignInPrompt } from "@/lib/auth/use-sign-in-prompt";
import { stationsApi } from "@/lib/stations/api";
import { colomboDate, formatDay, formatServicePrice, formatSlot } from "@/lib/stations/format";
import { stationKeys, useSlots } from "@/lib/stations/hooks";
import type { ServiceItem } from "@/lib/stations/types";
import { uuid } from "@/lib/uuid";
import { cn } from "@/lib/utils";

/** How far ahead the dialog offers days; station-service takes bookings up to 60 days ahead. */
const DAYS_AHEAD = 14;

/** "Book a time": the station's free times, a service, a phone number; the owner accepts or declines. */
export function BookingPanel({ stationId, stationName, ownerId, services, bookingsOpen }: {
  stationId: string;
  stationName: string;
  ownerId: string;
  services: ServiceItem[];
  bookingsOpen: boolean;
}) {
  const user = useAuthStore((state) => state.user);
  // While the session is being restored, wait rather than ask a signed-in person to sign in.
  const restoring = useAuthStore((state) => state.status === "loading");
  const signIn = useSignInPrompt();
  const [open, setOpen] = useState(false);

  if (!bookingsOpen) {
    return <p className="text-sm text-muted-foreground">This station doesn&apos;t take bookings online. Call to arrange a time.</p>;
  }
  if (user?.id === ownerId) {
    return (
      <p className="text-sm text-muted-foreground">
        Customers book times here. <Link href={`/account/stations/${stationId}/bookings`} className="font-medium text-primary hover:underline">See your bookings</Link>
      </p>
    );
  }

  return (
    <>
      <Button size="lg" className="w-full" pending={restoring} onClick={() => (user ? setOpen(true) : signIn("book a time"))}>
        <CalendarPlusIcon /> Book a time
      </Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent className="max-w-xl">
          <DialogTitle>Book a time at {stationName}</DialogTitle>
          <DialogDescription>Choose a day and a time. The station confirms or suggests another; we&apos;ll let you know.</DialogDescription>
          {open && <BookingForm stationId={stationId} services={services} phone={user?.phone ?? ""} onDone={() => setOpen(false)} />}
        </DialogContent>
      </Dialog>
    </>
  );
}

function BookingForm({ stationId, services, phone, onDone }: {
  stationId: string;
  services: ServiceItem[];
  phone: string;
  onDone: () => void;
}) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  // Made when the dialog opens (never while rendering on the server), and sent with every
  // attempt of this request: a retry or double click returns the same booking.
  const [days] = useState(() => {
    const now = new Date();
    return Array.from({ length: DAYS_AHEAD }, (_, i) => colomboDate(now, i));
  });
  const key = useRef(uuid());
  const [date, setDate] = useState(days[0]);
  const [time, setTime] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [phoneError, setPhoneError] = useState<string>();
  const slots = useSlots(stationId, date);

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const number = String(data.get("phone") ?? "").trim();
    if (!/^[+0-9 ()-]{7,30}$/.test(number)) {
      setPhoneError("Enter a phone number the station can call");
      return;
    }
    setPhoneError(undefined);
    if (!time) return;
    setBusy(true);
    try {
      await stationsApi.book(stationId, key.current, {
        startsAt: time, phone: number, serviceKey: String(data.get("service") ?? "") || undefined,
        note: String(data.get("note") ?? "").trim() || undefined,
      });
      await queryClient.invalidateQueries({ queryKey: stationKeys.myBookings });
      toast.success("Request sent", {
        description: "The station will confirm it. You'll get a notification and an email.",
        action: { label: "My bookings", onClick: () => router.push("/account/bookings") },
      });
      onDone();
    } catch (error) {
      toast.error(errorMessage(error));
      // A taken time: show the day's times again.
      await queryClient.invalidateQueries({ queryKey: stationKeys.slots(stationId, date) });
      key.current = uuid();
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-5">
      {services.length > 0 && (
        <FormField id={`${id}-service`} label="Service">
          <NativeSelect id={`${id}-service`} name="service" defaultValue="">
            <option value="">Not sure yet</option>
            {services.map((service) => (
              <option key={service.key} value={service.key}>{service.name} · {formatServicePrice(service.price)}</option>
            ))}
          </NativeSelect>
        </FormField>
      )}

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-1.5 text-sm font-medium">Day</legend>
        <div className="-mx-1 flex gap-2 overflow-x-auto px-1 pb-1">
          {days.map((day, i) => (
            <button key={day} type="button" aria-pressed={day === date} onClick={() => { setDate(day); setTime(null); }}
              className="flex shrink-0 flex-col items-center border px-3 py-2 text-xs transition-colors hover:border-foreground aria-pressed:border-primary aria-pressed:bg-primary/[0.06] aria-pressed:text-primary">
              <span className="font-semibold">{i === 0 ? "Today" : i === 1 ? "Tomorrow" : formatDay(day).split(" ")[0]}</span>
              <span className="text-muted-foreground tabular-nums">{formatDay(day).split(" ").slice(1).join(" ")}</span>
            </button>
          ))}
        </div>
      </fieldset>

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-1.5 text-sm font-medium">Time</legend>
        {slots.isPending ? (
          <div className="grid grid-cols-3 gap-2 sm:grid-cols-4">{Array.from({ length: 8 }, (_, i) => <Skeleton key={i} className="h-10" />)}</div>
        ) : slots.isError ? (
          <p className="text-sm text-destructive">{errorMessage(slots.error)}</p>
        ) : slots.data.length === 0 ? (
          <p className="text-sm text-muted-foreground">No times left on {formatDay(date)}. Try another day.</p>
        ) : (
          <div role="radiogroup" aria-label="Times" className="grid grid-cols-3 gap-2 sm:grid-cols-4">
            {slots.data.map((slot) => (
              <button key={slot.startsAt} type="button" role="radio" aria-checked={time === slot.startsAt} disabled={!slot.available}
                onClick={() => setTime(slot.startsAt)}
                className={cn("h-10 border text-sm font-medium tabular-nums transition-colors hover:border-foreground",
                  "aria-checked:border-primary aria-checked:bg-primary aria-checked:text-primary-foreground",
                  "disabled:cursor-not-allowed disabled:text-muted-foreground disabled:line-through disabled:hover:border-border")}>
                {formatSlot(slot.startsAt)}
                {!slot.available && <span className="sr-only"> (full)</span>}
              </button>
            ))}
          </div>
        )}
      </fieldset>

      <FormField id={`${id}-phone`} label="Your phone number" error={phoneError} hint="The station calls this number if it needs to.">
        <Input {...describedBy(`${id}-phone`, phoneError)} name="phone" type="tel" autoComplete="tel" defaultValue={phone} required />
      </FormField>
      <FormField id={`${id}-note`} label="Note for the station (optional)" hint="Your vehicle, or what you need done.">
        <Textarea id={`${id}-note`} name="note" maxLength={500} rows={2} />
      </FormField>

      <div className="flex flex-wrap items-center justify-between gap-3 border-t pt-4">
        <p className="text-sm text-muted-foreground" aria-live="polite">
          {time ? <>Asking for <span className="font-medium text-foreground">{formatDay(date)}, {formatSlot(time)}</span></> : "Choose a time"}
        </p>
        <Button type="submit" disabled={!time} pending={busy}><CalendarCheckIcon /> Send request</Button>
      </div>
    </form>
  );
}
