"use client";

import { useSyncExternalStore } from "react";
import { timeAgo } from "@/lib/listings/format";

const noop = () => () => {};

/**
 * "3 days ago" in the browser. The server (and cached pages) render the fixed date
 * instead, so a cached page never shows a relative time computed at render time.
 */
export function RelativeTime({ iso, prefix = "" }: { iso: string; prefix?: string }) {
  const hydrated = useSyncExternalStore(noop, () => true, () => false);
  const absolute = new Date(iso).toLocaleDateString("en", { day: "numeric", month: "short", year: "numeric", timeZone: "UTC" });
  return (
    <time dateTime={iso} title={absolute}>
      {prefix}
      {hydrated ? timeAgo(iso) : absolute}
    </time>
  );
}
