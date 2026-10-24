"use client";

import { ChevronLeftIcon, ChevronRightIcon } from "lucide-react";
import { useState } from "react";
import { Button } from "@/components/ui/button";
import { addDays, formatDate, formatMonth, isTaken } from "@/lib/rentals/format";
import type { BusyDays } from "@/lib/rentals/types";
import { cn } from "@/lib/utils";

const WEEKDAYS = ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"];

export interface DayRange {
  from: string | null;
  to: string | null;
}

/** The first of the month a day is in. */
const monthOf = (date: string) => `${date.slice(0, 7)}-01`;

/** The first of the month after. */
const nextMonth = (first: string) => {
  const date = new Date(`${first}T00:00:00Z`);
  date.setUTCMonth(date.getUTCMonth() + 1);
  return date.toISOString().slice(0, 10);
};

const prevMonth = (first: string) => {
  const date = new Date(`${first}T00:00:00Z`);
  date.setUTCMonth(date.getUTCMonth() - 1);
  return date.toISOString().slice(0, 10);
};

/** The month's days in weeks from Monday, with nulls before the 1st and after the last day. */
function weeks(first: string): (string | null)[][] {
  const start = new Date(`${first}T00:00:00Z`);
  const lead = (start.getUTCDay() + 6) % 7;
  const days: (string | null)[] = Array.from({ length: lead }, () => null);
  for (let day = first; day.slice(0, 7) === first.slice(0, 7); day = addDays(day, 1)) days.push(day);
  while (days.length % 7 !== 0) days.push(null);
  return Array.from({ length: days.length / 7 }, (_, i) => days.slice(i * 7, i * 7 + 7));
}

/**
 * A month at a time, taken days crossed out. With `onChange`, tapping a free day picks the
 * pickup day and the next tap the return day; a range can't run over a taken day.
 */
export function AvailabilityCalendar({ today, lastDay, busy, value, onChange }: {
  today: string;
  /** Nothing after this day can be picked (how far ahead the owner takes requests). */
  lastDay: string;
  busy: BusyDays[];
  value?: DayRange;
  onChange?: (range: DayRange) => void;
}) {
  const [month, setMonth] = useState(monthOf(value?.from ?? today));
  const picking = Boolean(onChange);

  const pick = (day: string) => {
    if (!onChange) return;
    const from = value?.from;
    if (!from || value?.to || day < from) {
      onChange({ from: day, to: null });
      return;
    }
    // The range must not cross a taken day.
    for (let d = from; d <= day; d = addDays(d, 1)) {
      if (isTaken(d, busy)) {
        onChange({ from: day, to: null });
        return;
      }
    }
    onChange({ from, to: day });
  };

  const selected = (day: string) => value?.from != null && (day === value.from || (value.to != null && day >= value.from && day <= value.to));

  return (
    <div className="flex flex-col gap-3">
      <div className="flex items-center justify-between">
        <Button variant="ghost" size="icon" className="size-8" aria-label="Previous month" disabled={month <= monthOf(today)}
          onClick={() => setMonth(prevMonth(month))}><ChevronLeftIcon /></Button>
        <p className="font-semibold" aria-live="polite">{formatMonth(month)}</p>
        <Button variant="ghost" size="icon" className="size-8" aria-label="Next month" disabled={nextMonth(month) > lastDay}
          onClick={() => setMonth(nextMonth(month))}><ChevronRightIcon /></Button>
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
                const past = day < today || day > lastDay;
                const taken = isTaken(day, busy);
                const chosen = selected(day);
                const label = `${formatDate(day)}${taken ? ", taken" : past ? ", not available" : ""}`;
                return (
                  <td key={j} className="p-0.5">
                    {picking ? (
                      <button type="button" disabled={past || taken} aria-pressed={chosen} aria-label={label} onClick={() => pick(day)}
                        className={cn("h-9 w-full tabular-nums transition-colors hover:bg-muted disabled:cursor-not-allowed disabled:text-muted-foreground disabled:hover:bg-transparent",
                          taken && "line-through decoration-destructive/70", chosen && "bg-primary text-primary-foreground hover:bg-primary")}>
                        {Number(day.slice(8))}
                      </button>
                    ) : (
                      <span aria-label={label} className={cn("block h-9 leading-9 tabular-nums", past && "text-muted-foreground",
                        taken && "bg-destructive/10 text-muted-foreground line-through decoration-destructive/70")}>
                        {Number(day.slice(8))}
                      </span>
                    )}
                  </td>
                );
              })}
            </tr>
          ))}
        </tbody>
      </table>
      <p className="flex items-center gap-3 text-xs text-muted-foreground">
        <span className="flex items-center gap-1.5"><span aria-hidden className="inline-block size-3 bg-destructive/10" /> Taken</span>
        {picking && <span className="flex items-center gap-1.5"><span aria-hidden className="inline-block size-3 bg-primary" /> Your days</span>}
      </p>
    </div>
  );
}
