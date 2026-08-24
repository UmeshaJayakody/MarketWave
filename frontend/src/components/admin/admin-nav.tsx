"use client";

import { BadgeDollarSignIcon, FlagIcon, ShieldCheckIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";

const ITEMS = [
  { href: "/admin/moderation", label: "Review queue", icon: ShieldCheckIcon },
  { href: "/admin/reports", label: "Reports", icon: FlagIcon },
  { href: "/admin/pricing", label: "Pricing", icon: BadgeDollarSignIcon },
];

export function AdminNav() {
  const pathname = usePathname();
  return (
    <nav aria-label="Admin" className={SIDE_NAV}>
      {ITEMS.map(({ href, label, icon: Icon }) => (
        <Link
          key={href}
          href={href}
          aria-current={pathname === href ? "page" : undefined}
          className={SIDE_LINK}
        >
          <Icon />
          {label}
        </Link>
      ))}
    </nav>
  );
}
