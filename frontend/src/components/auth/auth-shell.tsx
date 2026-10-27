import { ArrowLeftIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import type { ReactNode } from "react";
import { Logo } from "@/components/layout/logo";
import { ThemeToggle } from "@/components/layout/theme-toggle";

const VISUALS = {
  "sign-in": {
    image: "/images/auth/sign-in.jpg",
    position: "50% 52%",
    eyebrow: "Welcome back",
    headline: "Pick up where you left off.",
    points: ["Your saved ads, searches and alerts", "Chats with sellers, on any device", "Your bids and reservations in one place"],
  },
  "sign-up": {
    image: "/images/auth/sign-up.jpg",
    position: "62% 50%",
    eyebrow: "Join MarketWave",
    headline: "Join free. Sell with free ads every month.",
    points: ["Free ads in every category, every month", "The price history of every model before you deal", "Dealers get their own branded website"],
  },
  recovery: {
    image: "/images/safety.jpg",
    position: "50% 50%",
    eyebrow: "Account help",
    headline: "Stuck? We'll get you moving.",
    points: ["Reset links work for 30 minutes", "We never ask for your password by email or phone", "A new password signs you out everywhere else"],
  },
} as const;

export type AuthVisual = keyof typeof VISUALS;

/**
 * Sign-in, sign-up and account recovery. Large screens: a night photo panel with what the
 * account gives you, beside the form. Phones: a short photo strip with the logo, then the form.
 */
export function AuthShell({ visual, children }: { visual: AuthVisual; children: ReactNode }) {
  const { image, position, eyebrow, headline, points } = VISUALS[visual];
  return (
    <div className="grid min-h-dvh lg:grid-cols-2">
      <aside className="night relative isolate hidden flex-col justify-between overflow-hidden p-10 lg:flex xl:p-12">
        {/* Not preloaded: only one of the two copies of the photo is ever shown, and a hidden lazy image is never fetched. */}
        <Image src={image} alt="" fill sizes="50vw" className="-z-20 object-cover" style={{ objectPosition: position }} />
        <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(180deg,rgb(6_6_7/0.6)_0%,rgb(6_6_7/0.05)_32%,rgb(6_6_7/0.55)_62%,rgb(6_6_7/0.96)_100%)]" />
        <Logo />
        <div className="flex max-w-md flex-col gap-5">
          <p className="eyebrow">{eyebrow}</p>
          <p className="title">{headline}</p>
          <ul className="hairline-brand mt-2 flex flex-col gap-3 pt-6 text-night-subtle">
            {points.map((point) => (
              <li key={point} className="flex items-baseline gap-3">
                <span aria-hidden className="size-2 shrink-0 -translate-y-px bg-brand" />
                {point}
              </li>
            ))}
          </ul>
        </div>
      </aside>

      <div className="flex min-w-0 flex-col">
        <div className="night relative isolate h-[140px] overflow-hidden lg:hidden">
          <Image src={image} alt="" fill sizes="100vw" className="-z-20 object-cover" style={{ objectPosition: position }} />
          <div aria-hidden className="absolute inset-0 -z-10 bg-[linear-gradient(0deg,rgb(6_6_7/0.85),rgb(6_6_7/0.2))]" />
          <div className="flex h-full items-end p-4 sm:px-6">
            <Logo />
          </div>
        </div>
        <div className="flex items-center justify-between px-4 py-3 sm:px-6 lg:px-10 lg:py-5">
          <Link href="/" className="inline-flex items-center gap-1.5 text-sm text-muted-foreground transition-colors hover:text-foreground">
            <ArrowLeftIcon className="size-4" /> Back to MarketWave
          </Link>
          <ThemeToggle />
        </div>
        <main id="main" className="flex flex-1 items-start justify-center px-4 pt-6 pb-14 sm:px-6 lg:items-center lg:pt-4">
          <div className="w-full max-w-[420px]">{children}</div>
        </main>
      </div>
    </div>
  );
}
