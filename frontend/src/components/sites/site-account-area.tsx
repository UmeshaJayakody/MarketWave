"use client";

import { BellIcon, CalendarClockIcon, HeartIcon, LayoutGridIcon, MessageSquareIcon, SlidersHorizontalIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef } from "react";
import { LogoLoader } from "@/components/layout/logo-loader";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";
import { useCurrentTabInView } from "@/components/layout/use-current-tab-in-view";
import { useAuthStore } from "@/lib/auth/store";
import { useUnreadChats } from "@/lib/chat/hooks";
import { useLikedAds } from "@/lib/listings/hooks";
import { useMyPreorders } from "@/lib/preorders/hooks";
import { isActive } from "@/lib/preorders/status";
import { useCustomerSite, useFeature } from "@/lib/sites/customer";
import type { SiteFeature } from "@/lib/sites/types";

const ITEMS: { href: string; label: string; icon: typeof BellIcon; feature?: SiteFeature }[] = [
  { href: "/account", label: "Overview", icon: LayoutGridIcon },
  { href: "/account/preorders", label: "My pre-orders", icon: CalendarClockIcon, feature: "preorders" },
  { href: "/account/messages", label: "Messages", icon: MessageSquareIcon, feature: "chat" },
  { href: "/account/saved", label: "Saved vehicles", icon: HeartIcon, feature: "saved" },
  { href: "/account/notifications", label: "Notifications", icon: BellIcon, feature: "notifications" },
  { href: "/account/settings", label: "Settings", icon: SlidersHorizontalIcon },
];

const isCurrent = (pathname: string, href: string) =>
  href === "/account" ? pathname === href : pathname === href || pathname.startsWith(`${href}/`);

/** The account's pages on a dealer's site, leaving out the features the dealer switched off. */
export function SiteAccountNav() {
  const site = useCustomerSite();
  const pathname = usePathname();
  const nav = useRef<HTMLElement>(null);
  useCurrentTabInView(nav, pathname);
  const items = ITEMS.filter((item) => !item.feature || site?.features[item.feature] !== false);
  return (
    <nav ref={nav} aria-label="Account" className={SIDE_NAV}>
      {items.map(({ href, label, icon: Icon }) => (
        <Link key={href} href={href} aria-current={isCurrent(pathname, href) ? "page" : undefined} className={SIDE_LINK}>
          <Icon />
          {label}
        </Link>
      ))}
    </nav>
  );
}

/** The top of the account pages: the dealer's welcome (set in the editor) and their photo. */
export function SiteAccountHeader() {
  const site = useCustomerSite();
  const pathname = usePathname();
  if (!site) return null;
  const area = site.accounts.area ?? {};
  // A conversation or a pre-order carries the page's own heading.
  const Heading = pathname.startsWith("/account/messages") || /^\/account\/preorders\/[^/]+/.test(pathname) ? "p" : "h1";
  return (
    <div className="flex flex-col gap-4">
      {area.image && (
        <div className="relative h-32 overflow-hidden rounded-lg @3xl:h-44">
          <Image src={area.image} alt="" fill unoptimized sizes="100vw" className="object-cover" />
        </div>
      )}
      <div className="flex flex-col gap-2">
        <Heading className="text-[2rem] leading-none font-bold tracking-[-0.04em]">{area.welcome || "My account"}</Heading>
        {area.text && <p className="max-w-2xl whitespace-pre-line text-muted-foreground">{area.text}</p>}
      </div>
    </div>
  );
}

/** The account's first page: how many pre-orders, unread messages and saved vehicles there are. */
export function SiteAccountOverview() {
  const user = useAuthStore((state) => state.user);
  const preordersOn = useFeature("preorders");
  const chatOn = useFeature("chat");
  const savedOn = useFeature("saved");
  const preorders = useMyPreorders(preordersOn);
  const unread = useUnreadChats();
  const saved = useLikedAds();

  const tiles = [
    preordersOn && { href: "/account/preorders", label: "Pre-orders on their way", icon: CalendarClockIcon,
      value: preorders.data?.filter((registration) => isActive(registration.status)).length },
    chatOn && { href: "/account/messages", label: "Conversations with new messages", icon: MessageSquareIcon,
      value: unread.data?.conversations },
    savedOn && { href: "/account/saved", label: "Saved vehicles", icon: HeartIcon, value: saved.data?.length },
  ].filter((tile) => tile !== false);

  return (
    <div className="flex flex-col gap-6">
      <p className="text-lg">Hello{user ? `, ${user.firstName}` : ""}.</p>
      <ul className="grid gap-4 @xl:grid-cols-3">
        {tiles.map(({ href, label, icon: Icon, value }) => (
          <li key={href}>
            <Link href={href} className="flex h-full flex-col gap-3 rounded-lg border bg-card p-5 transition-colors hover:border-foreground/40">
              <Icon className="size-5 text-primary-text" />
              {value === undefined ? <LogoLoader size="small" className="h-9 w-12 flex-none place-items-start" /> : <span className="font-mono text-3xl font-semibold tabular-nums">{value}</span>}
              <span className="text-sm text-muted-foreground">{label}</span>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
