"use client";

import { BadgeDollarSignIcon, BookOpenIcon, CarFrontIcon, FlagIcon, MapPinnedIcon, ShieldCheckIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef } from "react";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";
import { useCurrentTabInView } from "@/components/layout/use-current-tab-in-view";
import { hasRole, useAuthStore } from "@/lib/auth/store";

const ITEMS = [
  { href: "/admin/moderation", label: "Review queue", icon: ShieldCheckIcon },
  { href: "/admin/reports", label: "Reports", icon: FlagIcon },
  { href: "/admin/stations", label: "Stations", icon: MapPinnedIcon },
  { href: "/admin/rentals", label: "Rentals", icon: CarFrontIcon },
  { href: "/admin/guides", label: "Reviews & guides", icon: BookOpenIcon },
  // Changing prices is for admins; moderators would only get "not allowed".
  { href: "/admin/pricing", label: "Pricing", icon: BadgeDollarSignIcon, adminOnly: true },
];

export function AdminNav() {
  const pathname = usePathname();
  const user = useAuthStore((state) => state.user);
  const admin = hasRole(user, "ADMIN");
  const nav = useRef<HTMLElement>(null);
  useCurrentTabInView(nav, pathname);
  return (
    <nav ref={nav} aria-label="Admin" className={SIDE_NAV}>
      {ITEMS.filter((item) => !item.adminOnly || admin).map(({ href, label, icon: Icon }) => (
        <Link
          key={href}
          href={href}
          aria-current={pathname === href || pathname.startsWith(`${href}/`) ? "page" : undefined}
          className={SIDE_LINK}
        >
          <Icon />
          {label}
        </Link>
      ))}
    </nav>
  );
}
