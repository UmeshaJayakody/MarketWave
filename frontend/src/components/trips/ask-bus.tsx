"use client";

import { useQueryClient } from "@tanstack/react-query";
import { MessageSquareIcon, PlusIcon, RouteIcon, SendIcon } from "lucide-react";
import Link from "next/link";
import { useRouter, useSearchParams } from "next/navigation";
import { useId, useState, type FormEvent } from "react";
import { toast } from "sonner";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { Dialog, DialogContent, DialogDescription, DialogTitle, DialogTrigger } from "@/components/ui/dialog";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { OptionCard } from "@/components/ui/option-card";
import { QueryState } from "@/components/ui/query-state";
import { Skeleton } from "@/components/ui/skeleton";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage } from "@/lib/api/problem";
import { useAuthStore } from "@/lib/auth/store";
import { useSignInPrompt } from "@/lib/auth/use-sign-in-prompt";
import { chatApi } from "@/lib/chat/api";
import { chatKeys } from "@/lib/chat/cache";
import { formatDays } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { tripsApi } from "@/lib/trips/api";
import { PURPOSE_LABELS } from "@/lib/trips/format";
import { tripKeys, useMyTrips } from "@/lib/trips/hooks";
import type { BusDetail, TripSummary } from "@/lib/trips/types";
import { uuid } from "@/lib/uuid";

const PHONE = /^[+0-9 ()-]{7,30}$/;

/** A trip that can still take a bus: not cancelled, not started, no bus booked yet. */
const askable = (trip: TripSummary, today: string) =>
  !trip.cancelled && trip.startsOn >= today && trip.busStatus !== "CONFIRMED" && trip.busStatus !== "COMPLETED";

/**
 * "Ask this bus for your trip": the traveller picks one of their planned trips (or plans one),
 * and the operator gets the whole schedule to price. A trip is only ever seen by its traveller
 * and the operators they ask.
 */
export function AskBus({ bus }: { bus: BusDetail }) {
  const user = useAuthStore((state) => state.user);
  const restoring = useAuthStore((state) => state.status === "loading");
  const signIn = useSignInPrompt();
  const [open, setOpen] = useState(false);

  if (user?.id === bus.ownerId) {
    return (
      <p className="text-sm text-muted-foreground">
        This is your bus. <Link href="/account/rentals/trip-requests" className="font-medium text-primary hover:underline">See trip requests</Link>
      </p>
    );
  }
  return (
    <>
      <Button size="lg" className="w-full" pending={restoring} onClick={() => (user ? setOpen(true) : signIn("ask this bus for your trip"))}>
        <RouteIcon /> Ask for your trip
      </Button>
      <Dialog open={open} onOpenChange={setOpen}>
        <DialogContent className="max-h-[calc(100dvh-2rem)] max-w-xl overflow-y-auto">
          <DialogTitle>Ask {bus.name}</DialogTitle>
          <DialogDescription>
            {bus.operator.name} sees your trip&apos;s days and schedule and sends a price for the whole trip. You confirm the one you like.
          </DialogDescription>
          {open && <AskForm bus={bus} phone={user?.phone ?? ""} />}
        </DialogContent>
      </Dialog>
    </>
  );
}

function AskForm({ bus, phone }: { bus: BusDetail; phone: string }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const today = useToday();
  const trips = useMyTrips();
  const wanted = useSearchParams().get("trip");
  const [chosen, setChosen] = useState<string | null>(null);
  const [key, setKey] = useState(uuid);
  const [error, setError] = useState<string | undefined>();
  const [busy, setBusy] = useState(false);

  const submit = async (event: FormEvent<HTMLFormElement>, tripId: string) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const number = String(data.get("phone") ?? "").trim();
    if (!PHONE.test(number)) {
      setError("Enter a phone number the operator can call");
      return;
    }
    setError(undefined);
    setBusy(true);
    try {
      await tripsApi.ask(tripId, bus.id, key, number, String(data.get("message") ?? "").trim() || undefined);
      await queryClient.invalidateQueries({ queryKey: tripKeys.all });
      toast.success("Sent to the operator", { description: "We'll let you know when they send a price." });
      router.push(`/account/trips/${tripId}`);
    } catch (failure) {
      toast.error(errorMessage(failure));
      setBusy(false);
    }
  };

  return (
    <QueryState query={trips} loading={<Skeleton className="h-40" />}>
      {(list) => {
        const open = today ? list.filter((trip) => askable(trip, today)) : [];
        const tripId = chosen ?? (open.find((trip) => trip.id === wanted) ?? open[0])?.id ?? null;
        const trip = open.find((candidate) => candidate.id === tripId);
        if (!trip) {
          return (
            <div className="flex flex-col gap-4">
              <p className="text-sm">Plan your trip first: the days, how many are going, where the bus picks you up, and where you&apos;ll go each day.</p>
              <Button asChild><Link href={`/account/trips/new?bus=${encodeURIComponent(bus.slug)}`}><PlusIcon /> Plan a trip</Link></Button>
            </div>
          );
        }
        return (
          <form onSubmit={(event) => submit(event, trip.id)} noValidate className="flex flex-col gap-5">
            <fieldset className="flex flex-col gap-2">
              <legend className="mb-1.5 text-sm font-medium">Which trip?</legend>
              {open.map((candidate) => (
                <OptionCard key={candidate.id} name={`${id}-trip`} label={candidate.title} checked={candidate.id === trip.id}
                  description={`${formatDays(candidate.startsOn, candidate.endsOn)} · ${candidate.groupSize} people · ${PURPOSE_LABELS[candidate.purpose]}`}
                  onChange={() => { setChosen(candidate.id); setKey(uuid()); }} />
              ))}
              <Link href={`/account/trips/new?bus=${encodeURIComponent(bus.slug)}`} className="w-fit text-sm font-medium text-primary hover:underline">
                Plan another trip
              </Link>
            </fieldset>
            {trip.groupSize > bus.seats && (
              <Alert variant="error">This bus seats {bus.seats}, and your group is {trip.groupSize}. Look for a bigger bus.</Alert>
            )}
            <FormField id={`${id}-phone`} label="Your phone" error={error} hint="The operator may call to talk the trip through.">
              <Input {...describedBy(`${id}-phone`, error)} name="phone" type="tel" autoComplete="tel" defaultValue={phone} />
            </FormField>
            <FormField id={`${id}-message`} label="Anything else? (optional)">
              <Textarea id={`${id}-message`} name="message" rows={3} maxLength={1000}
                placeholder="e.g. Two elders in the group; we'd like to leave by 6 AM." />
            </FormField>
            <Button type="submit" size="lg" pending={busy} disabled={trip.groupSize > bus.seats}><SendIcon /> Ask for a price</Button>
          </form>
        );
      }}
    </QueryState>
  );
}

const QUESTIONS = [
  "Is the bus free on our days?",
  "Can the crew stay overnight with us?",
  "What does the price include?",
];

/** A conversation with the bus's operator, before asking or about a trip. */
export function MessageOperator({ bus }: { bus: BusDetail }) {
  const user = useAuthStore((state) => state.user);
  const restoring = useAuthStore((state) => state.status === "loading");
  const signIn = useSignInPrompt();
  const router = useRouter();
  const queryClient = useQueryClient();
  const [open, setOpen] = useState(false);
  const [text, setText] = useState(QUESTIONS[0]);
  const [sending, setSending] = useState(false);
  const [clientMessageId, setClientMessageId] = useState(uuid);

  if (user?.id === bus.ownerId) return null;

  const send = async () => {
    if (!text.trim()) return;
    setSending(true);
    try {
      const { conversation } = await chatApi.startAboutTripBus(bus.id, text.trim(), clientMessageId);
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
            signIn("message the operator");
          }
        }}>
          <MessageSquareIcon /> Message the operator
        </Button>
      </DialogTrigger>
      <DialogContent>
        <DialogTitle>Message {bus.operator.name}</DialogTitle>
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
