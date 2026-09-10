"use client";

import { RotateCcwIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { useEffect, useTransition } from "react";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";

/**
 * What a page shows when it fails to load (usually a service briefly down): what happened in
 * plain words, Try again (which fetches the page afresh), and a way home. The reference lets
 * support find the server-side log.
 */
export function ErrorPanel({ error, retry }: { error: Error & { digest?: string }; retry: () => void }) {
  const [retrying, startRetry] = useTransition();

  useEffect(() => {
    console.error(error);
  }, [error]);

  return (
    <section className="flex flex-1 items-center py-16 sm:py-24">
      <Container className="grid items-center gap-12 lg:grid-cols-[1.1fr_0.9fr] lg:gap-20">
        <div className="flex max-w-xl flex-col gap-5">
          <p className="eyebrow">Something went wrong</p>
          <h1 className="title">We couldn&apos;t load this page.</h1>
          <p className="text-muted-foreground">
            It is usually a moment&apos;s hiccup on our side, and nothing you did. Try again, or head back to the home page.
          </p>
          <div className="mt-2 flex flex-wrap gap-3">
            <Button size="lg" pending={retrying} onClick={() => startRetry(() => retry())}>
              <RotateCcwIcon /> Try again
            </Button>
            <Button size="lg" variant="outline" asChild><Link href="/">Go to the home page</Link></Button>
          </div>
          {error.digest && (
            <p className="font-mono text-xs text-muted-foreground">Reference: {error.digest}</p>
          )}
        </div>
        <div className="relative hidden aspect-[4/3] overflow-hidden bg-night lg:block">
          <Image src="/images/safety.jpg" alt="" fill sizes="40vw" className="object-cover" />
        </div>
      </Container>
    </section>
  );
}
