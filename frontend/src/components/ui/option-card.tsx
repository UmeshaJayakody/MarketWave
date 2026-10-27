import { CheckIcon } from "lucide-react";
import type { ComponentProps, ReactNode } from "react";
import { cn } from "@/lib/utils";

/**
 * A choice drawn as a card: a real radio button or checkbox (keyboard, forms and screen
 * readers work as usual) with a label, an optional description and icon, and one look for
 * "selected" everywhere.
 */
export function OptionCard({
  label,
  description,
  icon,
  aside,
  media,
  type = "radio",
  className,
  ...input
}: Omit<ComponentProps<"input">, "type"> & {
  type?: "radio" | "checkbox";
  label: ReactNode;
  description?: ReactNode;
  icon?: ReactNode;
  /** On the right, before the check mark: a price, a count. */
  aside?: ReactNode;
  /** A picture of the choice across the top (a template's colours). */
  media?: ReactNode;
}) {
  return (
    <label
      className={cn(
        "relative flex items-start gap-3 border bg-card p-3.5 transition-colors hover:border-foreground/40",
        // Wrapped lines stay at the top when a grid row makes the card taller.
        media && "flex-wrap content-start",
        "has-checked:border-primary has-checked:bg-primary/[0.04] has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-ring",
        "has-disabled:cursor-not-allowed has-disabled:opacity-60",
        className,
      )}
    >
      <input type={type} className="peer sr-only" {...input} />
      {media && <span aria-hidden className="basis-full">{media}</span>}
      {icon && (
        <span aria-hidden className="mt-0.5 text-muted-foreground peer-checked:text-primary [&_svg]:size-5">{icon}</span>
      )}
      <span className="flex min-w-0 flex-1 flex-col gap-0.5">
        <span className="text-sm font-semibold">{label}</span>
        {description && <span className="text-xs text-muted-foreground">{description}</span>}
      </span>
      {aside && <span className="flex shrink-0 items-center gap-2 self-center">{aside}</span>}
      <span aria-hidden
        className={cn("mt-0.5 grid size-[18px] shrink-0 place-items-center border border-border-strong text-primary-foreground transition-colors",
          "peer-checked:border-primary peer-checked:bg-primary [&>svg]:opacity-0 peer-checked:[&>svg]:opacity-100",
          type === "radio" && "rounded-full")}>
        <CheckIcon className="size-3" strokeWidth={3} />
      </span>
    </label>
  );
}
