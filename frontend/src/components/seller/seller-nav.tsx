"use client";

import { CalendarCheckIcon, CreditCardIcon, LayoutDashboardIcon, ListIcon, PlusIcon, StoreIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";

const ITEMS = [
  { href: "/seller", label: "Overview", icon: LayoutDashboardIcon, exact: true },
  { href: "/seller/ads", label: "My ads", icon: ListIcon, exact: false },
  { href: "/seller/preorders", label: "Reservations", icon: CalendarCheckIcon, exact: false },
  { href: "/seller/store", label: "Store & website", icon: StoreIcon, exact: false },
  { href: "/seller/billing", label: "Ad slots & billing", icon: CreditCardIcon, exact: false },
  { href: "/sell", label: "Post an ad", icon: PlusIcon, exact: true },
];

export function SellerNav() {
  return <SellerNavLinks pathname={usePathname()} />;
}

/** Also the Suspense fallback (no active item) on dynamic routes, where the path is only known at request time. */
export function SellerNavLinks({ pathname }: { pathname: string }) {
  return (
    <nav aria-label="Seller" className="flex gap-1 overflow-x-auto md:flex-col">
      {ITEMS.map(({ href, label, icon: Icon, exact }) => {
        const active = exact ? pathname === href : pathname.startsWith(href);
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
