"use client";

import { useQueryClient } from "@tanstack/react-query";
import { CalendarRangeIcon, MessageSquareIcon, SendIcon } from "lucide-react";
import Link from "next/link";
import { useRouter } from "next/navigation";
import { useId, useRef, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { OptionCard } from "@/components/ui/option-card";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { useSignInPrompt } from "@/lib/auth/use-sign-in-prompt";
import { chatApi } from "@/lib/chat/api";
import { chatKeys } from "@/lib/chat/cache";
import { rentalsApi } from "@/lib/rentals/api";
import { TIMES, addDays, colomboToday, formatDays, lkr, rentalDays } from "@/lib/rentals/format";
import { rentalKeys, useBusyDays, useQuote } from "@/lib/rentals/hooks";
import type { VehicleDetail } from "@/lib/rentals/types";
import { uuid } from "@/lib/uuid";
import { AvailabilityCalendar, type DayRange } from "./availability-calendar";

/** How far ahead renters can ask, as rental-service allows. */
const BOOKING_DAYS = 180;

/** The price a day and "Ask for these days": the owner accepts or declines. */
export function RequestPanel({ vehicle }: { vehicle: VehicleDetail }) {
  const user = useAuthStore((state) => state.user);
  const restoring = useAuthStore((state) => state.status === "loading");
  const signIn = useSignInPrompt();
  const [open, setOpen] = useState(false);

  if (user?.id === vehicle.ownerId) {
    return (
      <p className="text-sm text-muted-foreground">
        This is your vehicle. <Link href="/account/rentals/requests" className="font-medium text-primary hover:underline">See your requests</Link>
      </p>
    );
  }
  return (
    <>
      <Button size="lg" className="w-full" pending={restoring} onClick={() => (user ? setOpen(true) : signIn("rent this vehicle"))}>
        <CalendarRangeIcon /> Choose your days
      </Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent className="max-h-[calc(100dvh-2rem)] max-w-2xl overflow-y-auto">
          <DialogTitle>Rent {vehicle.title}</DialogTitle>
          <DialogDescription>Pick your days. The owner confirms, and you pay them directly at pickup.</DialogDescription>
          {open && <RequestForm vehicle={vehicle} phone={user?.phone ?? ""} onDone={() => setOpen(false)} />}
        </DialogContent>
      </Dialog>
    </>
  );
}

function RequestForm({ vehicle, phone, onDone }: { vehicle: VehicleDetail; phone: string; onDone: () => void }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  // Made when the dialog opens, and sent with every attempt of this request: a retry returns the same booking.
  const [today] = useState(() => colomboToday(new Date()));
  const key = useRef(uuid());
  const lastDay = addDays(today, BOOKING_DAYS);
  const [range, setRange] = useState<DayRange>({ from: null, to: null });
  const [withDriver, setWithDriver] = useState(vehicle.driverOption === "WITH_DRIVER");
  const [phoneError, setPhoneError] = useState<string>();
  const [busy, setBusy] = useState(false);
  const days = useBusyDays(vehicle.id, today, lastDay);
  const ready = range.from != null && range.to != null;
  const quote = useQuote(vehicle.id, ready ? range.from : null, ready ? range.to : null, withDriver);
  const length = ready ? rentalDays(range.from!, range.to!) : 0;
  const lengthProblem = ready && (length < vehicle.minDays || length > vehicle.maxDays)
    ? vehicle.minDays === vehicle.maxDays ? `This vehicle is rented for ${vehicle.minDays} days.`
      : `This vehicle is rented for ${vehicle.minDays} to ${vehicle.maxDays} days.`
    : null;

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    if (!ready || lengthProblem) return;
    const data = new FormData(event.currentTarget);
    const number = String(data.get("phone") ?? "").trim();
    if (!/^[+0-9 ()-]{7,30}$/.test(number)) {
      setPhoneError("Enter a phone number the owner can call");
      return;
    }
    setPhoneError(undefined);
    setBusy(true);
    try {
      await rentalsApi.book(vehicle.id, key.current, {
        startsOn: range.from!, endsOn: range.to!, withDriver,
        pickupMinute: Number(data.get("pickup")), returnMinute: Number(data.get("return")), phone: number,
        pickupPlace: String(data.get("place") ?? "").trim() || undefined, message: String(data.get("message") ?? "").trim() || undefined,
      });
      await queryClient.invalidateQueries({ queryKey: rentalKeys.myBookings });
      toast.success("Request sent", {
        description: "The owner will confirm it. You'll get a notification and an email.",
        action: { label: "My rentals", onClick: () => router.push("/account/rental-bookings") },
      });
      onDone();
    } catch (error) {
      toast.error(errorMessage(error));
      await queryClient.invalidateQueries({ queryKey: ["rentals", "busy", vehicle.id] });
      key.current = uuid();
    } finally {
      setBusy(false);
    }
  };

  return (
    <form onSubmit={submit} className="flex flex-col gap-5">
      {vehicle.driverOption === "EITHER" && (
        <fieldset className="grid gap-2 sm:grid-cols-2">
          <legend className="mb-1.5 text-sm font-medium">Who drives?</legend>
          <OptionCard name={`${id}-driver`} label="I'll drive" description="Bring your licence" checked={!withDriver}
            onChange={() => setWithDriver(false)} />
          <OptionCard name={`${id}-driver`} label="With the owner's driver"
            description={vehicle.driverDailyRate != null ? `${lkr(vehicle.driverDailyRate)} a day more` : undefined}
            checked={withDriver} onChange={() => setWithDriver(true)} />
        </fieldset>
      )}
      {vehicle.driverOption === "WITH_DRIVER" && (
        <p className="text-sm text-muted-foreground">Comes with the owner&apos;s driver
          {vehicle.driverDailyRate != null && <>, {lkr(vehicle.driverDailyRate)} a day</>}.</p>
      )}

      <fieldset className="flex flex-col gap-2">
        <legend className="mb-1.5 text-sm font-medium">Your days</legend>
        {days.isPending ? <LogoLoader size="section" className="h-72" /> : (
          <AvailabilityCalendar today={today} lastDay={lastDay} busy={days.data ?? []} value={range} onChange={setRange} />
        )}
        <p className="text-sm" aria-live="polite">
          {!range.from ? "Tap your pickup day." : !range.to ? "Now tap your return day."
            : <span className="font-medium">{formatDays(range.from, range.to)} · {length} {length === 1 ? "day" : "days"}</span>}
        </p>
        {lengthProblem && <p className="text-sm text-destructive">{lengthProblem}</p>}
      </fieldset>

      <div className="grid grid-cols-2 gap-3">
        <FormField id={`${id}-pickup`} label="Pickup time">
          <NativeSelect id={`${id}-pickup`} name="pickup" defaultValue={9 * 60}>
            {TIMES.map(([minutes, label]) => <option key={minutes} value={minutes}>{label}</option>)}
          </NativeSelect>
        </FormField>
        <FormField id={`${id}-return`} label="Return time">
          <NativeSelect id={`${id}-return`} name="return" defaultValue={18 * 60}>
            {TIMES.map(([minutes, label]) => <option key={minutes} value={minutes}>{label}</option>)}
          </NativeSelect>
        </FormField>
      </div>

      {ready && !lengthProblem && (
        <div className="border bg-subtle p-4 text-sm" aria-live="polite">
          {quote.isPending ? <LogoLoader size="small" className="h-16" /> : quote.isError ? (
            <p className="text-destructive">{errorMessage(quote.error)}</p>
          ) : (
            <dl className="flex flex-col gap-1.5">
              <div className="flex justify-between gap-4"><dt>Vehicle, {quote.data.days} {quote.data.days === 1 ? "day" : "days"}</dt>
                <dd className="tabular-nums">{lkr(quote.data.vehicleAmount)}</dd></div>
              {quote.data.driverAmount > 0 && (
                <div className="flex justify-between gap-4"><dt>Driver</dt><dd className="tabular-nums">{lkr(quote.data.driverAmount)}</dd></div>
              )}
              <div className="flex justify-between gap-4 border-t pt-1.5 font-semibold"><dt>Total</dt>
                <dd className="tabular-nums">{lkr(quote.data.total)}</dd></div>
              {quote.data.deposit != null && quote.data.deposit > 0 && (
                <div className="flex justify-between gap-4 text-muted-foreground"><dt>Deposit, returned after</dt>
                  <dd className="tabular-nums">{lkr(quote.data.deposit)}</dd></div>
              )}
              {quote.data.kmIncluded != null && (
                <p className="text-xs text-muted-foreground">Includes {quote.data.kmIncluded.toLocaleString("en")} km
                  {vehicle.extraKmRate != null && <>, then {lkr(vehicle.extraKmRate)} a km</>}.</p>
              )}
            </dl>
          )}
        </div>
      )}

      <FormField id={`${id}-phone`} label="Your phone number" error={phoneError} hint="The owner calls this number to arrange pickup.">
        <Input {...describedBy(`${id}-phone`, phoneError)} name="phone" type="tel" autoComplete="tel" defaultValue={phone} required />
      </FormField>
      <FormField id={`${id}-place`} label="Where you'd like to collect it (optional)" hint={`The owner is in ${vehicle.city}.`}>
        <Input id={`${id}-place`} name="place" maxLength={200} />
      </FormField>
      <FormField id={`${id}-message`} label="Message for the owner (optional)">
        <Textarea id={`${id}-message`} name="message" rows={2} maxLength={1000} placeholder="Your trip, how many people, anything they should know" />
      </FormField>

      <div className="flex justify-end border-t pt-4">
        <Button type="submit" disabled={!ready || Boolean(lengthProblem)} pending={busy}><SendIcon /> Send request</Button>
      </div>
    </form>
  );
}

const QUESTIONS = ["Is it free on my days?", "Can you deliver it?", "Is the price for the driver negotiable?"];

/** Message the owner about the vehicle; continues the conversation if there is one. */
export function MessageOwner({ vehicle }: { vehicle: VehicleDetail }) {
  const user = useAuthStore((state) => state.user);
  const restoring = useAuthStore((state) => state.status === "loading");
  const signIn = useSignInPrompt();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [text, setText] = useState(QUESTIONS[0]);
  const [sending, setSending] = useState(false);
  const [clientMessageId, setClientMessageId] = useState(uuid);

  if (user?.id === vehicle.ownerId) return null;

  const send = async () => {
    if (!text.trim()) return;
    setSending(true);
    try {
      const { conversation } = await chatApi.startAboutRental(vehicle.id, text.trim(), clientMessageId);
      void queryClient.invalidateQueries({ queryKey: chatKeys.all });
      router.push(`/messages/${conversation.id}`);
    } catch (error) {
      toast.error(errorMessage(error));
      setSending(false);
    }
  };

  return (
    <Dialog open={open} onOpenChange={setOpen}>
      <DialogTrigger asChild>
        <Button size="lg" variant="outline" className="w-full" pending={restoring} onClick={(event) => {
          if (!user) {
            event.preventDefault();
            signIn("message the owner");
          }
        }}>
          <MessageSquareIcon /> Message the owner
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Message {vehicle.host.name}</DialogTitle>
        <DialogDescription>They&apos;ll see it straight away, or get an email if they&apos;re away.</DialogDescription>
        <ChipGroup label="Quick questions">
          {QUESTIONS.map((question) => (
            <Chip key={question} variant="choice" asChild>
              <button type="button" aria-pressed={text === question} onClick={() => { setText(question); setClientMessageId(uuid()); }}>
                {question}
              </button>
            </Chip>
          ))}
        </ChipGroup>
        <Textarea aria-label="Your message" rows={4} maxLength={2000} value={text}
          onChange={(event) => { setText(event.target.value); setClientMessageId(uuid()); }} />
        <Button onClick={send} pending={sending} disabled={!text.trim()}><SendIcon /> Send message</Button>
      </DialogContent>
    </Dialog>
  );
}
