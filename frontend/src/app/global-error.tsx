"use client";

import "./globals.css";

/**
 * When even the root layout fails. It replaces the whole document, so it brings its own
 * <html>, styles and title, and keeps to plain markup that cannot fail in turn.
 */
export default function GlobalError({ error, retry }: { error: Error & { digest?: string }; retry: () => void }) {
  return (
    <html lang="en">
      <body className="night flex min-h-dvh flex-col items-center justify-center gap-5 px-6 text-center">
        <title>Something went wrong · MarketWave</title>
        <p className="eyebrow">MarketWave</p>
        <h1 className="title">Something went wrong.</h1>
        <p className="max-w-md text-night-subtle">MarketWave could not load. Try again in a moment.</p>
        <button type="button" onClick={() => retry()}
          className="mt-2 h-12 bg-brand px-6 font-semibold text-brand-foreground transition-colors hover:bg-[color-mix(in_oklab,var(--brand)_85%,black)]">
          Try again
        </button>
        {error.digest && <p className="font-mono text-xs text-night-muted">Reference: {error.digest}</p>}
      </body>
    </html>
  );
}
