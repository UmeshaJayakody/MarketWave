"use client";

import { CheckIcon, GitCompareArrowsIcon } from "lucide-react";
import { toast } from "sonner";
import { Button } from "@/components/ui/button";
import { useCompareTray } from "@/lib/compare/store";
import type { TrayItem } from "@/lib/compare/types";
import { cn } from "@/lib/utils";

/**
 * Puts a vehicle in the compare tray, or takes it out. `card`: an icon under the card's heart
 * (above the card's link; its name is for screen readers and the tooltip); `page`: a full button beside the ad's price.
 */
export function CompareButton({ item, variant = "card", className }: { item: TrayItem; variant?: "card" | "page"; className?: string }) {
  const chosen = useCompareTray((state) => state.items.some((entry) => entry.id === item.id));
  const add = useCompareTray((state) => state.add);
  const remove = useCompareTray((state) => state.remove);

  const toggle = () => {
    if (chosen) {
      remove(item.id);
      return;
    }
    if (add(item) === "full") {
      toast("You're comparing two already", { description: "Take one out of the compare tray to add this one." });
    }
  };

  if (variant === "page") {
    return (
      <Button variant="outline" size="sm" aria-pressed={chosen} onClick={toggle} className={className}>
        {chosen ? <CheckIcon /> : <GitCompareArrowsIcon />} {chosen ? "In your compare tray" : "Compare"}
      </Button>
    );
  }
  return (
    <button type="button" aria-pressed={chosen} aria-label={`${chosen ? "Remove from" : "Add to"} compare: ${item.title}`}
      title={chosen ? "In your compare tray" : "Compare"} onClick={toggle}
      className={cn("relative z-10 inline-flex size-9 items-center justify-center rounded-pill backdrop-blur transition-colors [&_svg]:size-4",
        chosen ? "bg-primary text-primary-foreground" : "bg-black/55 text-white hover:bg-black/75", className)}>
      {chosen ? <CheckIcon aria-hidden /> : <GitCompareArrowsIcon aria-hidden />}
    </button>
  );
}
