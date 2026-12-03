"use client";

import { useQueryClient } from "@tanstack/react-query";
import { BedDoubleIcon, PlusIcon, RouteIcon, Trash2Icon } from "lucide-react";
import { useRouter } from "next/navigation";
import { useId, useState, type FormEvent, type ReactNode } from "react";
import { toast } from "sonner";
import { LocationPicker, type Point } from "@/components/stations/location-picker";
import { Alert } from "@/components/ui/alert";
import { Button } from "@/components/ui/button";
import { FormField, describedBy } from "@/components/ui/form-field";
import { Input } from "@/components/ui/input";
import { NativeSelect } from "@/components/ui/native-select";
import { Textarea } from "@/components/ui/textarea";
import { errorMessage, isApiError } from "@/lib/api/problem";
import { addDays, formatDay } from "@/lib/rentals/format";
import { useToday } from "@/lib/rentals/hooks";
import { tripsApi } from "@/lib/trips/api";
import { PURPOSES, PURPOSE_LABELS, clockOf, dayNumber, estimateKm, minuteOf, tripDays } from "@/lib/trips/format";
import { tripKeys } from "@/lib/trips/hooks";
import type { Trip, TripInput, TripPurpose } from "@/lib/trips/types";
import { uuid } from "@/lib/uuid";
import { TownInput, type Place } from "./town-input";

/** As rental-service allows: a trip is at most 30 days. */
const MAX_DAYS = 30;

interface StopDraft {
  key: string;
  day: string;
  time: string;
  place: Place;
  note: string;
  overnight: boolean;
}

function Panel({ title, description, children }: { title: string; description?: string; children: ReactNode }) {
  return (
    <section className="flex flex-col gap-5 border bg-card p-5 sm:p-6">
      <div className="flex flex-col gap-1">
        <h2 className="text-lg font-bold tracking-tight">{title}</h2>
        {description && <p className="text-sm text-muted-foreground">{description}</p>}
      </div>
      {children}
    </section>
  );
}

const draftsOf = (trip?: Trip): StopDraft[] => (trip?.stops ?? []).map((stop) => ({
  key: uuid(), day: stop.day, time: stop.minute == null ? "" : clockOf(stop.minute),
  place: { name: stop.place, latitude: stop.latitude, longitude: stop.longitude }, note: stop.note ?? "", overnight: stop.overnight,
}));

/** In the order rental-service keeps them: by day, then time, untimed stops first. */
const ordered = (stops: StopDraft[]) => [...stops].sort((a, b) =>
  a.day === b.day ? (minuteOf(a.time) ?? -1) - (minuteOf(b.time) ?? -1) : a.day < b.day ? -1 : 1);

/**
 * Plans a trip, or changes one: who's going, when, where the bus picks them up, and each day's
 * stops (with the nights away). Only the traveller sees it, and the operators they ask. With a
 * bus confirmed (`booked`), the days and a bigger group are fixed; the schedule can still change.
 * `bus`: a bus the traveller came from, to go back to and ask once the trip is saved.
 */
export function TripForm({ trip, booked = false, bus, onSaved }: { trip?: Trip; booked?: boolean; bus?: string; onSaved?: () => void }) {
  const id = useId();
  const router = useRouter();
  const queryClient = useQueryClient();
  const today = useToday();
  const [startsOn, setStartsOn] = useState(trip?.startsOn ?? "");
  const [endsOn, setEndsOn] = useState(trip?.endsOn ?? "");
  const [pickup, setPickup] = useState<Point | null>(trip ? { latitude: trip.pickupLatitude, longitude: trip.pickupLongitude } : null);
  const [pickupPlace, setPickupPlace] = useState(trip?.pickupPlace ?? "");
  const [stops, setStops] = useState<StopDraft[]>(() => draftsOf(trip));
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [serverProblems, setServerProblems] = useState<string[]>([]);
  const [saving, setSaving] = useState(false);
  const field = (name: string) => `${id}-${name}`;

  const datesValid = Boolean(startsOn && endsOn && startsOn <= endsOn && endsOn <= addDays(startsOn, MAX_DAYS - 1));
  const days = datesValid ? tripDays(startsOn, endsOn) : [];
  const stray = stops.filter((stop) => !days.includes(stop.day));
  const km = estimateKm(pickup, ordered(stops).map((stop) => stop.place));

  const change = (key: string, patch: Partial<StopDraft>) =>
    setStops((list) => list.map((stop) => (stop.key === key ? { ...stop, ...patch } : stop)));
  const add = (day: string) =>
    setStops((list) => [...list, { key: uuid(), day, time: "", place: { name: "", latitude: null, longitude: null }, note: "", overnight: false }]);
  const remove = (key: string) => setStops((list) => list.filter((stop) => stop.key !== key));

  const submit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const data = new FormData(event.currentTarget);
    const text = (name: string) => String(data.get(name) ?? "").trim();
    const group = Number(text("groupSize"));
    const problems: Record<string, string> = {};
    if (text("title").length < 3) problems.title = "Name the trip, like “Office trip to the hills”";
    if (!(group >= 1 && group <= 80)) problems.groupSize = "1 to 80 people";
    if (!startsOn || (!trip && today && startsOn < today)) problems.startsOn = "Today or later";
    if (!datesValid) problems.endsOn = `On or after the first day, and at most ${MAX_DAYS} days`;
    if (pickupPlace.trim().length < 2) problems.pickupPlace = "Where the bus picks you up";
    if (!pickup) problems.pickup = "Put the pin where the bus picks you up";
    if (stops.some((stop) => !stop.place.name.trim())) problems.stops = "Name each stop, or remove the empty ones";
    else if (stray.length > 0) problems.stops = "Some stops aren't on your trip's days: move them to a day, or remove them";
    setErrors(problems);
    setServerProblems([]);
    if (Object.keys(problems).length > 0) {
      toast.error("Some details need fixing. They're marked below.");
      return;
    }
    const input: TripInput = {
      title: text("title"), purpose: text("purpose") as TripPurpose, groupSize: group, startsOn, endsOn,
      pickupPlace: pickupPlace.trim(), pickupLatitude: pickup!.latitude, pickupLongitude: pickup!.longitude,
      notes: text("notes") || undefined,
      stops: ordered(stops).map((stop) => ({
        day: stop.day, minute: minuteOf(stop.time), place: stop.place.name.trim(), latitude: stop.place.latitude,
        longitude: stop.place.longitude, note: stop.note.trim() || undefined, overnight: stop.overnight,
      })),
      version: trip?.version,
    };
    setSaving(true);
    try {
      const saved = trip ? await tripsApi.updateTrip(trip.id, input) : await tripsApi.createTrip(input);
      await queryClient.invalidateQueries({ queryKey: tripKeys.all });
      if (trip) {
        toast.success("Trip saved");
        onSaved?.();
      } else {
        toast.success("Trip planned", { description: bus ? "Now ask the bus for a price." : "Now find a bus for it." });
        router.push(bus ? `/trips/buses/${encodeURIComponent(bus)}?trip=${saved.id}` : `/account/trips/${saved.id}`);
      }
    } catch (failure) {
      if (isApiError(failure) && failure.status === 409) {
        toast.error("This trip changed since you opened it. Reload the page, then make your change again.");
      } else {
        if (isApiError(failure) && Array.isArray(failure.problem.violations)) setServerProblems(failure.problem.violations as string[]);
        toast.error(errorMessage(failure));
      }
    } finally {
      setSaving(false);
    }
  };

  return (
    <form onSubmit={submit} noValidate className="flex flex-col gap-6">
      {serverProblems.length > 0 && (
        <Alert variant="error"><ul className="list-disc pl-5">{serverProblems.map((problem) => <li key={problem}>{problem}</li>)}</ul></Alert>
      )}
      {booked && <Alert>A bus is booked for these days and this group: you can change the schedule, or make the group smaller.</Alert>}

      <Panel title="The trip">
        <FormField id={field("title")} label="Name" error={errors.title}>
          <Input {...describedBy(field("title"), errors.title)} name="title" defaultValue={trip?.title} maxLength={100}
            placeholder="Office trip to the hills" />
        </FormField>
        <div className="grid gap-4 sm:grid-cols-4">
          <FormField id={field("purpose")} label="What for" className="sm:col-span-2">
            <NativeSelect id={field("purpose")} name="purpose" defaultValue={trip?.purpose ?? "TOUR"}>
              {PURPOSES.map((purpose) => <option key={purpose} value={purpose}>{PURPOSE_LABELS[purpose]}</option>)}
            </NativeSelect>
          </FormField>
          <FormField id={field("groupSize")} label="People going" error={errors.groupSize} className="sm:col-span-2">
            <Input {...describedBy(field("groupSize"), errors.groupSize)} name="groupSize" type="number" min={1} max={booked ? trip?.groupSize : 80}
              defaultValue={trip?.groupSize ?? ""} placeholder="25" />
          </FormField>
          <FormField id={field("startsOn")} label="First day" error={errors.startsOn} className="sm:col-span-2">
            <Input {...describedBy(field("startsOn"), errors.startsOn)} type="date" min={trip ? undefined : today ?? undefined} value={startsOn}
              disabled={booked} onChange={(event) => {
                setStartsOn(event.target.value);
                if (!endsOn || endsOn < event.target.value) setEndsOn(event.target.value);
              }} />
          </FormField>
          <FormField id={field("endsOn")} label="Last day" error={errors.endsOn} className="sm:col-span-2">
            <Input {...describedBy(field("endsOn"), errors.endsOn)} type="date" min={startsOn || undefined}
              max={startsOn ? addDays(startsOn, MAX_DAYS - 1) : undefined} value={endsOn} disabled={booked}
              onChange={(event) => setEndsOn(event.target.value)} />
          </FormField>
        </div>
        <FormField id={field("notes")} label="Notes for the operators (optional)" hint="Anything that helps them price it: luggage, elders, early starts.">
          <Textarea {...describedBy(field("notes"))} name="notes" rows={2} maxLength={1000} defaultValue={trip?.notes ?? ""} />
        </FormField>
      </Panel>

      <Panel title="Pickup" description="Where the bus collects your group on the first day, and brings you back to.">
        <FormField id={field("pickupPlace")} label="Place" error={errors.pickupPlace} className="sm:max-w-md">
          <Input {...describedBy(field("pickupPlace"), errors.pickupPlace)} value={pickupPlace} maxLength={200}
            placeholder="Colombo Fort railway station" onChange={(event) => setPickupPlace(event.target.value)} />
        </FormField>
        <div className="flex flex-col gap-1.5">
          <LocationPicker value={pickup} invalid={Boolean(errors.pickup)} place="the pickup point"
            onChange={(next, town) => { setPickup(next); if (town && !pickupPlace.trim()) setPickupPlace(town.name); }} />
          {errors.pickup && <p className="text-xs text-destructive">{errors.pickup}</p>}
        </div>
      </Panel>

      <Panel title="Day by day" description="Where you'll go each day. Pick towns from the suggestions so we can work out the distance; times are optional.">
        {errors.stops && <p className="text-sm text-destructive">{errors.stops}</p>}
        {days.length === 0 ? (
          <p className="text-sm text-muted-foreground">Choose the first and last day above, and the days show here.</p>
        ) : (
          <ol aria-label="Schedule" className="flex flex-col gap-4">
            {days.map((day) => (
              <li key={day} className="flex flex-col gap-3 border-l-2 border-brand pl-4">
                <p className="font-semibold">Day {dayNumber(days[0], day)} <span className="font-normal text-muted-foreground">· {formatDay(day)}</span></p>
                {stops.filter((stop) => stop.day === day).map((stop) => (
                  <StopRow key={stop.key} stop={stop} days={days} onChange={(patch) => change(stop.key, patch)} onRemove={() => remove(stop.key)} />
                ))}
                <Button variant="ghost" size="sm" className="w-fit" onClick={() => add(day)}><PlusIcon /> Add a stop</Button>
              </li>
            ))}
            {stray.length > 0 && (
              <li className="flex flex-col gap-3 border-l-2 border-destructive pl-4">
                <p className="font-semibold text-destructive">Not on your trip&apos;s days</p>
                {stray.map((stop) => (
                  <StopRow key={stop.key} stop={stop} days={days} onChange={(patch) => change(stop.key, patch)} onRemove={() => remove(stop.key)} />
                ))}
              </li>
            )}
          </ol>
        )}
        <p className="flex items-center gap-2 text-sm"><RouteIcon aria-hidden className="size-4 text-muted-foreground" />
          {km > 0 ? <>About <span className="font-semibold tabular-nums">{km} km</span> there and back, by road</> : "Pick towns for your stops to see the distance"}
        </p>
      </Panel>

      <div className="sticky bottom-0 z-10 -mx-1 flex flex-wrap items-center justify-between gap-3 border-t bg-background/95 px-1 py-4 backdrop-blur">
        <p className="text-sm text-muted-foreground">Only you see your trip, and the operators you ask for a price.</p>
        <Button type="submit" size="lg" pending={saving}>{trip ? "Save the trip" : "Save and find a bus"}</Button>
      </div>
    </form>
  );
}

function StopRow({ stop, days, onChange, onRemove }: {
  stop: StopDraft; days: string[]; onChange: (patch: Partial<StopDraft>) => void; onRemove: () => void;
}) {
  const id = useId();
  return (
    <div className="grid gap-2 border bg-background p-3 sm:grid-cols-[7.5rem_minmax(0,1fr)_minmax(0,1fr)_auto] sm:items-center">
      <div className="flex gap-2 sm:flex-col">
        <Input aria-label="Time (optional)" type="time" value={stop.time} className="h-9" onChange={(event) => onChange({ time: event.target.value })} />
        <NativeSelect aria-label="Day" value={days.includes(stop.day) ? stop.day : ""} className="h-9 sm:hidden"
          onChange={(event) => onChange({ day: event.target.value })}>
          {!days.includes(stop.day) && <option value="">Choose a day</option>}
          {days.map((day, index) => <option key={day} value={day}>Day {index + 1}</option>)}
        </NativeSelect>
      </div>
      <TownInput label="Place" value={stop.place} onChange={(place) => onChange({ place })} />
      <Input aria-label="Note (optional)" value={stop.note} maxLength={300} placeholder="Note (optional)" className="h-9"
        onChange={(event) => onChange({ note: event.target.value })} />
      <div className="flex items-center gap-1">
        <NativeSelect aria-label="Day" value={days.includes(stop.day) ? stop.day : ""} className="hidden h-9 w-auto sm:block"
          onChange={(event) => onChange({ day: event.target.value })}>
          {!days.includes(stop.day) && <option value="">Day?</option>}
          {days.map((day, index) => <option key={day} value={day}>Day {index + 1}</option>)}
        </NativeSelect>
        <label htmlFor={`${id}-night`} className="flex items-center gap-1.5 px-2 text-sm" title="The group stays the night here">
          <input id={`${id}-night`} type="checkbox" checked={stop.overnight} className="size-4 accent-primary"
            onChange={(event) => onChange({ overnight: event.target.checked })} />
          <BedDoubleIcon aria-hidden className="size-4 text-muted-foreground" /><span className="sr-only sm:not-sr-only">Night</span>
        </label>
        <Button variant="ghost" size="icon" aria-label={`Remove ${stop.place.name || "this stop"}`} onClick={onRemove}><Trash2Icon /></Button>
      </div>
    </div>
  );
}
