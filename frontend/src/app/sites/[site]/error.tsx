"use client";

import { useEffect, useTransition } from "react";

/**
 * A dealer's website page that failed to load. Neutral on purpose: no MarketWave branding on a
 * dealer's own site, and their theme may not have loaded; always light (`day`).
 */
export default function SiteError({ error, retry }: { error: Error & { digest?: string }; retry: () => void }) {
  const [retrying, startRetry] = useTransition();

  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <main className="day flex min-h-dvh flex-col items-center justify-center gap-4 bg-background px-6 text-center">
      <h1 className="text-2xl font-bold tracking-tight">This page didn&apos;t load</h1>
      <p className="max-w-sm text-sm text-muted-foreground">Please try again in a moment.</p>
      <button type="button" onClick={() => startRetry(() => retry())} disabled={retrying}
        className="mt-2 h-11 border border-foreground px-5 text-sm font-semibold transition-colors hover:bg-foreground hover:text-background disabled:opacity-60">
        {retrying ? "Trying again..." : "Try again"}
      </button>
      {error.digest && <p className="font-mono text-xs text-muted-foreground">Reference: {error.digest}</p>}
    </main>
  );
}
