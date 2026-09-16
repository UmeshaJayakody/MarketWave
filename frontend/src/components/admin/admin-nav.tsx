"use client";

import { BadgeDollarSignIcon, BookOpenIcon, FlagIcon, ShieldCheckIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";
import { hasRole, useAuthStore } from "@/lib/auth/store";

const ITEMS = [
  { href: "/admin/moderation", label: "Review queue", icon: ShieldCheckIcon },
  { href: "/admin/reports", label: "Reports", icon: FlagIcon },
  { href: "/admin/guides", label: "Reviews & guides", icon: BookOpenIcon },
  // Changing prices is for admins; moderators would only get "not allowed".
  { href: "/admin/pricing", label: "Pricing", icon: BadgeDollarSignIcon, adminOnly: true },
];

export function AdminNav() {
  const pathname = usePathname();
  const user = useAuthStore((state) => state.user);
  const admin = hasRole(user, "ADMIN");
  return (
    <nav aria-label="Admin" className={SIDE_NAV}>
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
