"use client";

import { useEffect, useState } from "react";
import { useCompareTray } from "@/lib/compare/store";
import { useAssistant } from "@/lib/assistant/store";
import { cn } from "@/lib/utils";
import { AssistantLogo } from "./assistant-logo";

/** Past this, the hero's slide controls have scrolled clear of the window's bottom corner. */
const CLEAR_OF_HERO = 120;

/**
 * Ask MarketWave in the window's bottom-right corner, on the home page: the logo, gently afloat
 * with its arcs turning slowly (still, with reduced motion), and its name beside it on hover. It
 * opens the same chat as the header's button. At the top of the page it waits just above the
 * hero's slide controls; while those scroll past it steps aside, then it settles in the corner.
 * It also steps aside while the chat is open or the compare tray sits in that corner.
 */
export function AssistantLauncher() {
  const open = useAssistant((state) => state.open);
  const setOpen = useAssistant((state) => state.setOpen);
  const comparing = useCompareTray((state) => state.items.length > 0);
  const [place, setPlace] = useState<"top" | "passing" | "corner">("top");

  useEffect(() => {
    let frame = 0;
    const update = () => {
      frame = 0;
      const y = window.scrollY;
      setPlace(y <= 4 ? "top" : y < CLEAR_OF_HERO ? "passing" : "corner");
    };
    const onScroll = () => {
      if (!frame) frame = requestAnimationFrame(update);
    };
    update();
    window.addEventListener("scroll", onScroll, { passive: true });
    return () => {
      window.removeEventListener("scroll", onScroll);
      cancelAnimationFrame(frame);
    };
  }, []);

  const away = open || comparing || place === "passing";

  return (
    <button type="button" onClick={() => setOpen(true)} aria-label="Questions? Ask MarketWave" tabIndex={away ? -1 : undefined}
      aria-hidden={away || undefined}
      className={cn("group fixed right-4 z-40 flex items-center gap-3 transition-[opacity,translate,bottom] duration-300 sm:right-6",
        place === "top" ? "bottom-[4.5rem] lg:bottom-[5.25rem]" : "bottom-4 sm:bottom-6",
        away && "pointer-events-none translate-y-3 opacity-0")}>
      <span aria-hidden
        className="day pointer-events-none hidden translate-x-1 border bg-background px-3 py-2 text-sm font-semibold opacity-0 shadow-overlay transition duration-200 group-hover:translate-x-0 group-hover:opacity-100 group-focus-visible:translate-x-0 group-focus-visible:opacity-100 sm:block">
        Questions? <span className="text-primary-text">Ask MarketWave</span>
      </span>
      {/* The logo alone, no tile; a soft shadow keeps it clear over the photos. */}
      <span className="assistant-float grid size-14 place-items-center">
        <AssistantLogo size={48} className="assistant-idle drop-shadow-[0_2px_6px_rgb(0_0_0/0.28)] transition-transform duration-200 group-hover:scale-110" />
      </span>
    </button>
  );
}
