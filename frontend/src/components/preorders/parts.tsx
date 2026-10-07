import { CheckIcon } from "lucide-react";
import { RelativeTime } from "@/components/ui/relative-time";
import type { Step } from "@/lib/preorders/types";
import { cn } from "@/lib/utils";

/** "7 of 10 places taken", with a bar; and why registration is closed, if it is. */
export function PlacesBar({ registered, places, open, className }: {
  registered: number;
  places: number;
  open: boolean;
  className?: string;
}) {
  const full = registered >= places;
  const left = Math.max(0, places - registered);
  return (
    <div className={cn("flex flex-col gap-1.5", className)}>
      <div className="flex items-baseline justify-between gap-3 text-sm">
        <span>
          <span className="font-semibold tabular-nums">{registered}</span>
          <span className="text-muted-foreground tabular-nums"> of {places} places taken</span>
        </span>
        <span className={cn("text-xs font-medium", full || !open ? "text-muted-foreground" : "text-primary-text")}>
          {full ? "Full" : !open ? "Registration closed" : `${left} ${left === 1 ? "place" : "places"} left`}
        </span>
      </div>
      <div className="h-1.5 overflow-hidden bg-muted" role="presentation">
        <div className={cn("h-full", full || !open ? "bg-muted-foreground" : "bg-brand")}
          style={{ width: `${Math.min(100, Math.round((registered / Math.max(places, 1)) * 100))}%` }} />
      </div>
    </div>
  );
}

/** A thin progress bar through the stages. */
export function StageProgress({ value, label }: { value: number; label: string }) {
  return (
    <div role="progressbar" aria-label={label} aria-valuenow={value} aria-valuemin={0} aria-valuemax={100}
      className="h-1.5 overflow-hidden bg-muted">
      <div className="h-full bg-brand" style={{ width: `${value}%` }} />
    </div>
  );
}

/** Every stage, done, current or still to come, with when it happened and the dealer's note. */
export function StageSteps({ steps }: { steps: Step[] }) {
  return (
    <ol aria-label="Progress" className="flex flex-col">
      {steps.map((step, index) => (
        <li key={step.key} aria-current={step.state === "CURRENT" ? "step" : undefined}
          className="grid grid-cols-[1.5rem_1fr] gap-x-3">
          <span className="flex flex-col items-center">
            <span className={cn("grid size-6 shrink-0 place-items-center rounded-pill border-2 text-[0.7rem] font-semibold",
              step.state === "DONE" && "border-brand bg-brand text-brand-foreground",
              step.state === "CURRENT" && "border-brand text-primary-text",
              step.state === "NEXT" && "border-border-strong text-muted-foreground")}>
              {step.state === "DONE" ? <CheckIcon className="size-3.5" strokeWidth={3} /> : index + 1}
            </span>
            {index < steps.length - 1 && (
              <span className={cn("w-0.5 flex-1", step.state === "DONE" ? "bg-brand" : "bg-border")} />
            )}
          </span>
          <div className={cn("flex flex-col gap-0.5 pb-5", index === steps.length - 1 && "pb-0")}>
            <span className={cn("font-medium leading-6", step.state === "NEXT" && "text-muted-foreground",
              step.state === "CURRENT" && "font-semibold")}>
              {step.label}
              {step.state === "CURRENT" && <span className="ml-2 text-xs font-medium text-primary-text">Now</span>}
            </span>
            {step.at && <span className="text-xs text-muted-foreground"><RelativeTime iso={step.at} /></span>}
            {step.note && <span className="text-sm whitespace-pre-line">{step.note}</span>}
          </div>
        </li>
      ))}
    </ol>
  );
}
