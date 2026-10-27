import type { ReactNode } from "react";
import { cn } from "@/lib/utils";

/**
 * One message: mine on the right in the brand colour, theirs on the left; a message that
 * failed to send is tinted. The time sits in the bubble's corner, at a readable 12px.
 */
export function ChatBubble({ mine, time, failed, children }: {
  mine: boolean;
  time?: string;
  failed?: boolean;
  children: ReactNode;
}) {
  return (
    <div className={cn("flex", mine ? "justify-end" : "justify-start")}>
      <div className={cn(
        "max-w-[80%] rounded-2xl px-3.5 py-2 text-[0.9375rem] leading-snug whitespace-pre-wrap break-words",
        mine ? "rounded-br-md bg-primary text-primary-foreground" : "rounded-bl-md bg-muted text-foreground",
        failed && "bg-destructive/15 text-foreground",
      )}>
        {children}
        {time && (
          <span className={cn("ml-2 inline-block translate-y-0.5 text-xs tabular-nums", mine && !failed ? "text-primary-foreground/75" : "text-muted-foreground")}>
            {time}
          </span>
        )}
      </div>
    </div>
  );
}
