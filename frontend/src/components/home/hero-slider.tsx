"use client";

import { ArrowRightIcon, ChevronLeftIcon, ChevronRightIcon, PauseIcon, PlayIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useEffect, useRef, useState, type KeyboardEvent, type PointerEvent, type ReactNode } from "react";
import { cn } from "@/lib/utils";
import type { HeroSlide } from "./hero-slides";

const pad = (n: number) => String(n).padStart(2, "0");

/**
 * The home hero: a slow crossfade between vehicle photos behind fixed content (the heading and
 * search, rendered on the server as children). A slide advances when its progress bar's CSS
 * animation ends, so there is no timer; the bar pauses while the visitor focuses the hero,
 * hovers the controls, switches tab or scrolls away, and stops for good on Pause. People who
 * prefer reduced motion get no autoplay at all (the bar has no animation to end).
 *
 * Each slide has a day photo for the light theme and a night one for the dark theme; the other
 * theme's photo is hidden and lazy, so the browser never downloads it.
 */
export function HeroSlider({ slides, children }: { slides: HeroSlide[]; children: ReactNode }) {
  const root = useRef<HTMLDivElement>(null);
  const [active, setActive] = useState(0);
  const [previous, setPrevious] = useState<number | null>(null);
  // Photos after the first load once it is on screen and the browser is idle.
  const [ready, setReady] = useState(false);
  const [userPaused, setUserPaused] = useState(false);
  const [holding, setHolding] = useState(false);
  const [focused, setFocused] = useState(false);
  const [hiddenTab, setHiddenTab] = useState(false);
  const [offscreen, setOffscreen] = useState(false);
  const [announcement, setAnnouncement] = useState("");
  const swipe = useRef<{ x: number; y: number } | null>(null);

  const paused = userPaused || holding || focused || hiddenTab || offscreen || !ready;
  const count = slides.length;
  const slide = slides[active];

  const show = (index: number, byVisitor = false) => {
    const next = (index + count) % count;
    setPrevious(active);
    setActive(next);
    setReady(true);
    if (byVisitor) setAnnouncement(`Slide ${next + 1} of ${count}: ${slides[next].label}`);
  };

  useEffect(() => {
    const onVisibility = () => setHiddenTab(document.hidden);
    document.addEventListener("visibilitychange", onVisibility);
    const observer = new IntersectionObserver(([entry]) => setOffscreen(entry.intersectionRatio < 0.4), {
      threshold: [0, 0.4, 1],
    });
    if (root.current) observer.observe(root.current);
    // In case the first photo's load event came before hydration.
    const fallback = setTimeout(() => setReady(true), 3000);
    return () => {
      document.removeEventListener("visibilitychange", onVisibility);
      observer.disconnect();
      clearTimeout(fallback);
    };
  }, []);

  const firstLoaded = () => {
    const idle = window.requestIdleCallback ?? ((callback: () => void) => window.setTimeout(callback, 200));
    idle(() => setReady(true));
  };

  const onRailKey = (event: KeyboardEvent<HTMLDivElement>) => {
    if (event.key !== "ArrowLeft" && event.key !== "ArrowRight") return;
    event.preventDefault();
    const next = (active + (event.key === "ArrowRight" ? 1 : -1) + count) % count;
    show(next, true);
    event.currentTarget.querySelectorAll<HTMLButtonElement>("button")[next]?.focus();
  };

  const onPointerDown = (event: PointerEvent) => {
    const fromForm = (event.target as HTMLElement).closest("form, input, a, button");
    swipe.current = event.pointerType !== "mouse" && !fromForm ? { x: event.clientX, y: event.clientY } : null;
  };
  const onPointerUp = (event: PointerEvent) => {
    const start = swipe.current;
    swipe.current = null;
    if (!start) return;
    const dx = event.clientX - start.x;
    if (Math.abs(dx) >= 50 && Math.abs(dx) > Math.abs(event.clientY - start.y)) show(active + (dx < 0 ? 1 : -1), true);
  };

  return (
    <div ref={root}
      className="relative flex h-full w-full flex-col"
      onFocus={() => setFocused(true)}
      onBlur={(event) => {
        if (!event.currentTarget.contains(event.relatedTarget as Node | null)) setFocused(false);
      }}
      onPointerDown={onPointerDown}
      onPointerUp={onPointerUp}>
      {children}

      <div role="group" aria-roledescription="carousel" aria-label="Vehicle types" className="contents">
        <div className="absolute inset-y-0 left-1/2 -z-10 w-full max-w-[90rem] -translate-x-1/2">
          {slides.map((item, index) => (ready || index === 0) && (
            <div key={item.image} role="group" aria-roledescription="slide"
              aria-label={`${index + 1} of ${count}: ${item.label}`} aria-hidden={index !== active}
              className={cn("absolute inset-0 transition-opacity duration-1000 ease-out",
                index === active ? "z-10 opacity-100" : "opacity-0")}>
              <div className="hero-photo overflow-hidden">
                <div className={cn("absolute inset-0",
                  (index === active || index === previous) && "motion-safe:animate-[kenburns_9s_ease-out_forwards]")}>
                  {/* Light is the default theme, so the first day photo is the one preloaded. */}
                  <Image src={item.day.image} alt={item.day.alt} fill preload={index === 0} sizes="(min-width: 1024px) 80vw, 100vw"
                    onLoad={index === 0 ? firstLoaded : undefined}
                    className="object-cover dark:hidden" style={{ objectPosition: `${item.day.focusX} 50%` }} />
                  <Image src={item.image} alt={item.alt} fill fetchPriority={index === 0 ? "high" : undefined}
                    sizes="(min-width: 1024px) 74vw, 100vw" onLoad={index === 0 ? firstLoaded : undefined}
                    className="hidden object-cover dark:block" style={{ objectPosition: `${item.focusX} 50%` }} />
                </div>
              </div>
            </div>
          ))}
        </div>

        <div className="relative z-10 mx-auto w-full max-w-7xl px-4 sm:px-6 lg:px-8"
          onPointerEnter={(event) => event.pointerType === "mouse" && setHolding(true)}
          onPointerLeave={() => setHolding(false)}>
          <div className="flex h-14 items-center gap-3 border-t border-border sm:gap-5 lg:h-16 dark:border-white/12">
            <p className="font-mono text-xs text-muted-foreground tabular-nums dark:text-night-muted" aria-hidden>
              <span className="text-foreground dark:text-night-foreground">{pad(active + 1)}</span> / {pad(count)}
            </p>
            <Link href={slide.href}
              className="group inline-flex min-w-0 items-center gap-2 text-sm font-semibold text-foreground dark:text-night-foreground">
              <span className="truncate">{slide.label}</span>
              <ArrowRightIcon className="size-4 shrink-0 text-brand transition-transform group-hover:translate-x-0.5" />
            </Link>

            <div role="group" aria-label="Choose a slide" onKeyDown={onRailKey}
              className="ml-auto flex items-center gap-1 sm:gap-1.5">
              {slides.map((item, index) => (
                <button key={item.image} type="button" onClick={() => show(index, true)}
                  aria-label={`Show slide ${index + 1}: ${item.label}`} aria-current={index === active ? "true" : undefined}
                  tabIndex={index === active ? 0 : -1}
                  className="group relative h-8 w-5 sm:w-8 lg:w-11">
                  <span className="absolute inset-x-0 top-1/2 h-0.5 -translate-y-1/2 overflow-hidden bg-foreground/15 transition-colors group-hover:bg-foreground/35 dark:bg-white/20 dark:group-hover:bg-white/40">
                    {index < active && <span className="absolute inset-0 bg-foreground/55 dark:bg-white/60" />}
                    {index === active && (
                      <span key={`${active}-${previous}`}
                        onAnimationEnd={() => show(active + 1)}
                        style={{ animationPlayState: paused ? "paused" : "running" }}
                        className="absolute inset-0 origin-left scale-x-0 bg-brand motion-safe:animate-[slide-progress_7s_linear_forwards] motion-reduce:scale-x-100" />
                    )}
                  </span>
                </button>
              ))}
            </div>

            <div className="flex items-center">
              <button type="button" onClick={() => show(active - 1, true)} aria-label="Previous slide"
                className="hidden size-9 place-items-center text-muted-foreground transition-colors hover:text-foreground sm:grid dark:text-night-subtle dark:hover:text-night-foreground">
                <ChevronLeftIcon className="size-5" />
              </button>
              <button type="button" onClick={() => show(active + 1, true)} aria-label="Next slide"
                className="hidden size-9 place-items-center text-muted-foreground transition-colors hover:text-foreground sm:grid dark:text-night-subtle dark:hover:text-night-foreground">
                <ChevronRightIcon className="size-5" />
              </button>
              <button type="button" onClick={() => setUserPaused((value) => !value)}
                aria-label={userPaused ? "Play slides" : "Pause slides"}
                className="ml-1 grid size-9 place-items-center border border-border-strong text-muted-foreground transition-colors hover:border-foreground/40 hover:text-foreground dark:border-white/15 dark:text-night-subtle dark:hover:border-white/40 dark:hover:text-night-foreground">
                {userPaused ? <PlayIcon className="size-4" /> : <PauseIcon className="size-4" />}
              </button>
            </div>
          </div>
        </div>

        <p aria-live="polite" className="sr-only">{announcement}</p>
      </div>
    </div>
  );
}
