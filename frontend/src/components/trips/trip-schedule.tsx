"use client";

import { BedDoubleIcon, ChevronLeftIcon, ChevronRightIcon, ClockIcon, MapPinIcon } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { formatDate, formatDay, formatMonth, formatTime } from "@/lib/rentals/format";
import { dayNumber, scheduleByDay } from "@/lib/trips/format";
import type { Trip } from "@/lib/trips/types";
import { cn } from "@/lib/utils";

const WEEKDAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

const monthOf = (date: string) => `${date.slice(0, 7)}-01`;

const shiftMonth = (first: string, by: number) => {
  const date = new Date(`${first}T00:00:00Z`);
  date.setUTCMonth(date.getUTCMonth() + by);
  return date.toISOString().slice(0, 10);
};

/** The month's days in weeks from Monday, with nulls before the 1st and after the last day. */
function weeks(first: string): (string | null)[][] {
  const start = new Date(`${first}T00:00:00Z`);
  const lead = (start.getUTCDay() + 6) % 7;
  const days: (string | null)[] = Array.from({ length: lead }, () => null);
  const month = first.slice(0, 7);
  for (let date = new Date(start); date.toISOString().slice(0, 7) === month; date.setUTCDate(date.getUTCDate() + 1)) {
    days.push(date.toISOString().slice(0, 10));
  }
  while (days.length % 7 !== 0) days.push(null);
  return Array.from({ length: days.length / 7 }, (_, i) => days.slice(i * 7, i * 7 + 7));
}

/** The trip on a calendar: its days marked, with how many stops each has and the nights away. */
export function TripCalendar({ trip }: { trip: Pick<Trip, "startsOn" | "endsOn" | "stops"> }) {
  const [month, setMonth] = useState(monthOf(trip.startsOn));
  const byDay = scheduleByDay(trip.startsOn, trip.endsOn, trip.stops);
  const nights = new Set(trip.stops.filter((stop) => stop.overnight).map((stop) => stop.day));
  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between">
        <Button variant="ghost" size="icon" className="size-8" aria-label="Previous month" disabled={month <= monthOf(trip.startsOn)}
          onClick={() => setMonth(shiftMonth(month, -1))}><ChevronLeftIcon /></Button>
        <p className="font-semibold" aria-live="polite">{formatMonth(month)}</p>
        <Button variant="ghost" size="icon" className="size-8" aria-label="Next month" disabled={month >= monthOf(trip.endsOn)}
          onClick={() => setMonth(shiftMonth(month, 1))}><ChevronRightIcon /></Button>
      </div>
      <table className="w-full table-fixed border-collapse text-center text-sm">
        <thead>
          <tr>{WEEKDAYS.map((day) => <th key={day} scope="col" className="pb-1 text-xs font-medium text-muted-foreground">{day}</th>)}</tr>
        </thead>
        <tbody>
          {weeks(month).map((week, i) => (
            <tr key={i}>
              {week.map((day, j) => {
                if (!day) return <td key={j} />;
                const stops = byDay.get(day);
                const onTrip = stops != null;
                const label = onTrip
                  ? `${formatDate(day)}, day ${dayNumber(trip.startsOn, day)}, ${stops.length} ${stops.length === 1 ? "stop" : "stops"}${nights.has(day) ? ", a night away" : ""}`
                  : formatDate(day);
                return (
                  <td key={j} className="p-0.5">
                    <span aria-label={label} className={cn("flex h-11 flex-col items-center justify-center tabular-nums",
                      onTrip ? "bg-primary text-primary-foreground" : "text-muted-foreground")}>
                      <span>{Number(day.slice(8))}</span>
                      {onTrip && (
                        <span aria-hidden className="flex items-center gap-0.5 text-[0.6rem] leading-none opacity-90">
                          {stops.length > 0 && <span>{stops.length}</span>}
                          {nights.has(day) && <BedDoubleIcon className="size-2.5" />}
                        </span>
                      )}
                    </span>
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
      <p className="flex flex-wrap items-center gap-3 text-xs text-muted-foreground">
        <span className="flex items-center gap-1.5"><span aria-hidden className="inline-block size-3 bg-primary" /> Trip days, with their stops</span>
        <span className="flex items-center gap-1.5"><BedDoubleIcon aria-hidden className="size-3.5" /> A night away</span>
      </p>
    </div>
  );
}

/** The trip's schedule, day by day, for the traveller and the operators they asked. */
export function TripSchedule({ trip }: { trip: Pick<Trip, "startsOn" | "endsOn" | "stops" | "pickupPlace"> }) {
  const byDay = scheduleByDay(trip.startsOn, trip.endsOn, trip.stops);
  const days = [...byDay.keys()];
  return (
    <ol aria-label="Schedule" className="flex flex-col">
      {days.map((day, index) => {
        const stops = byDay.get(day)!.map((i) => trip.stops[i]);
        return (
          <li key={day} className="flex flex-col gap-2 border-l-2 border-brand py-3 pl-4">
            <p className="font-semibold">Day {index + 1} <span className="font-normal text-muted-foreground">· {formatDay(day)}</span></p>
            <ul className="flex flex-col gap-1.5 text-sm">
              {index === 0 && <li className="flex items-start gap-2"><MapPinIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-primary" /> Pickup at {trip.pickupPlace}</li>}
              {stops.length === 0 && index > 0 && <li className="text-muted-foreground">No stops planned yet</li>}
              {stops.map((stop, i) => (
                <li key={i} className="flex items-start gap-2">
                  {stop.time ? <span className="flex w-[5.5rem] shrink-0 items-center gap-1 tabular-nums text-muted-foreground"><ClockIcon aria-hidden className="size-3.5" />{formatTime(stop.time)}</span>
                    : <span className="w-[5.5rem] shrink-0" />}
                  <span className="min-w-0">
                    <span className="font-medium">{stop.place}</span>
                    {stop.note && <span className="text-muted-foreground"> · {stop.note}</span>}
                    {stop.overnight && <span className="ml-1.5 inline-flex items-center gap-1 text-xs text-primary"><BedDoubleIcon aria-hidden className="size-3.5" /> Night here</span>}
                  </span>
                </li>
              ))}
              {index === days.length - 1 && <li className="flex items-start gap-2"><MapPinIcon aria-hidden className="mt-0.5 size-4 shrink-0 text-primary" /> Back to {trip.pickupPlace}</li>}
            </ul>
          </li>
        );
      })}
    </ol>
  );
}
