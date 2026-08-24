"use client";

import { BellIcon, CalendarCheckIcon, CarFrontIcon, HeartIcon, MegaphoneIcon, SearchIcon, ShieldCheckIcon, SlidersHorizontalIcon, UserIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";

const ITEMS = [
  { href: "/account", label: "Profile", icon: UserIcon },
  { href: "/account/saved", label: "Saved ads", icon: HeartIcon },
  { href: "/account/searches", label: "Saved searches", icon: SearchIcon },
  { href: "/account/garage", label: "My Garage", icon: CarFrontIcon },
  { href: "/account/wanted", label: "Wanted requests", icon: MegaphoneIcon },
  { href: "/account/preorders", label: "My reservations", icon: CalendarCheckIcon },
  { href: "/account/notifications", label: "Notifications", icon: BellIcon },
  { href: "/account/settings", label: "Settings", icon: SlidersHorizontalIcon },
  { href: "/account/security", label: "Security", icon: ShieldCheckIcon },
];

export function AccountNav() {
  const pathname = usePathname();
  return (
    <nav aria-label="Account" className={SIDE_NAV}>
      {ITEMS.map(({ href, label, icon: Icon }) => {
        const active = pathname === href;
        return (
          <Link
            key={href}
            href={href}
            aria-current={active ? "page" : undefined}
            className={SIDE_LINK}
          >
            <Icon />
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
