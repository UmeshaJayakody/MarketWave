"use client";

import { useEffect, type RefObject } from "react";

/**
 * Side navigation on phones is a row of tabs that scrolls sideways: bring the current tab
 * into the middle of it, so the page you are on is never hidden off the edge. Only the row
 * scrolls (scrollLeft), never the page.
 */
export function useCurrentTabInView(nav: RefObject<HTMLElement | null>, pathname: string) {
  useEffect(() => {
    const row = nav.current;
    if (!row || row.scrollWidth <= row.clientWidth) return;
    const current = row.querySelector<HTMLElement>('[aria-current="page"]');
    if (current) row.scrollTo({ left: current.offsetLeft - (row.clientWidth - current.offsetWidth) / 2 });
  }, [nav, pathname]);
}
