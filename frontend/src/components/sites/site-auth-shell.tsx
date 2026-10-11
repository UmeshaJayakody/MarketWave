"use client";

import Image from "next/image";
import type { ReactNode } from "react";
import { useCustomerSite } from "@/lib/sites/customer";

export type SiteAuthKind = "signIn" | "signUp";

/** The words a dealer starts with; they change them in the editor. */
export function authDefaults(kind: SiteAuthKind, storeName: string) {
  return kind === "signIn"
    ? { headline: "Welcome back", text: "Sign in to follow your pre-orders, read our messages and see the vehicles you saved." }
    : { headline: `Join ${storeName}`, text: "Pre-order vehicles before they land, message us about any vehicle, and save the ones you like." };
}

/**
 * A dealer site's sign-in and sign-up pages, in the site's own look: the dealer's photo with
 * their headline and words beside the form (set in the editor; the store's cover by default).
 */
export function SiteAuthShell({ kind, children }: { kind: SiteAuthKind; children: ReactNode }) {
  const site = useCustomerSite();
  if (!site) return children;
  const settings = site.accounts[kind] ?? {};
  const defaults = authDefaults(kind, site.name);
  const image = settings.image || site.coverUrl;
  const headline = settings.headline || defaults.headline;
  const text = settings.text || defaults.text;

  return (
    <div className="mx-auto grid max-w-6xl gap-8 px-4 py-8 @3xl:px-8 @4xl:grid-cols-2 @4xl:py-12">
      <aside className="night relative isolate flex min-h-40 flex-col justify-end overflow-hidden rounded-lg p-6 @4xl:min-h-[34rem] @4xl:p-10">
        {image ? (
          <Image src={image} alt="" fill unoptimized sizes="(min-width: 64rem) 50vw, 100vw" className="-z-20 object-cover" />
        ) : (
          <div aria-hidden className="glow-brand absolute inset-0 -z-20" />
        )}
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(180deg,rgb(6_6_7/0.15)_0%,rgb(6_6_7/0.35)_45%,rgb(6_6_7/0.9)_100%)]" />
        <div className="flex max-w-md flex-col gap-3">
          <p className="text-2xl leading-tight font-bold tracking-tight @4xl:text-4xl">{headline}</p>
          <p className="hidden whitespace-pre-line text-night-subtle @md:block">{text}</p>
        </div>
      </aside>
      <div className="flex justify-center @4xl:items-center">
        <div className="w-full max-w-[420px]">{children}</div>
      </div>
    </div>
  );
}
