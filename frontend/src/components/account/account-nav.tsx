"use client";

import { BellIcon, CalendarCheckIcon, CalendarClockIcon, CarFrontIcon, HeartIcon, KeyRoundIcon, MapPinnedIcon, MegaphoneIcon, RouteIcon, SearchIcon, ShieldCheckIcon, SlidersHorizontalIcon, UserIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef } from "react";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";
import { useCurrentTabInView } from "@/components/layout/use-current-tab-in-view";

const ITEMS = [
  { href: "/account", label: "Profile", icon: UserIcon },
  { href: "/account/saved", label: "Saved ads", icon: HeartIcon },
  { href: "/account/searches", label: "Saved searches", icon: SearchIcon },
  { href: "/account/garage", label: "My Garage", icon: CarFrontIcon },
  { href: "/account/wanted", label: "Wanted requests", icon: MegaphoneIcon },
  { href: "/account/preorders", label: "My pre-orders", icon: CalendarClockIcon },
  { href: "/account/bookings", label: "My bookings", icon: CalendarCheckIcon },
  { href: "/account/rental-bookings", label: "My rentals", icon: KeyRoundIcon },
  { href: "/account/trips", label: "My trips", icon: RouteIcon },
  { href: "/account/rentals", label: "Rent out", icon: CarFrontIcon },
  { href: "/account/stations", label: "My stations", icon: MapPinnedIcon },
  { href: "/account/notifications", label: "Notifications", icon: BellIcon },
  { href: "/account/settings", label: "Settings", icon: SlidersHorizontalIcon },
  { href: "/account/security", label: "Security", icon: ShieldCheckIcon },
];

/** "/account" is only current on itself; the others also on the pages below them. */
const isCurrent = (pathname: string, href: string) =>
  href === "/account" ? pathname === href : pathname === href || pathname.startsWith(`${href}/`);

export function AccountNav() {
  const pathname = usePathname();
  const nav = useRef<HTMLElement>(null);
  useCurrentTabInView(nav, pathname);
  return (
    <nav ref={nav} aria-label="Account" className={SIDE_NAV}>
      {ITEMS.map(({ href, label, icon: Icon }) => (
        <Link key={href} href={href} aria-current={isCurrent(pathname, href) ? "page" : undefined} className={SIDE_LINK}>
          <Icon />
          {label}
        </Link>
      ))}
    </nav>
  );
}
