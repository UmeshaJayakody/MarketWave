"use client";

import { BellIcon, CalendarCheckIcon, CarFrontIcon, HeartIcon, MegaphoneIcon, SearchIcon, ShieldCheckIcon, SlidersHorizontalIcon, UserIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";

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
    <nav aria-label="Account" className="flex gap-1 overflow-x-auto md:flex-col">
      {ITEMS.map(({ href, label, icon: Icon }) => {
        const active = pathname === href;
        return (
          <Link
            key={href}
            href={href}
            aria-current={active ? "page" : undefined}
            className={cn(
              "flex shrink-0 items-center gap-2 rounded-md px-3 py-2 text-sm font-medium transition",
              active ? "bg-primary/10 text-primary" : "text-muted-foreground hover:bg-muted hover:text-foreground",
            )}
          >
            <Icon className="size-4" />
            {label}
          </Link>
        );
      })}
    </nav>
  );
}
