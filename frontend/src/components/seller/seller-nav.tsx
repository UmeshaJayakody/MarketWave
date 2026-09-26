"use client";

import { CalendarCheckIcon, CreditCardIcon, LayoutDashboardIcon, ListIcon, PlusIcon, StoreIcon } from "lucide-react";
import Link from "next/link";
import { usePathname } from "next/navigation";
import { useRef } from "react";
import { SIDE_LINK, SIDE_NAV } from "@/components/layout/side-nav";
import { useCurrentTabInView } from "@/components/layout/use-current-tab-in-view";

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
  const nav = useRef<HTMLElement>(null);
  useCurrentTabInView(nav, pathname);
  return (
    <nav ref={nav} aria-label="Seller" className={SIDE_NAV}>
      {ITEMS.map(({ href, label, icon: Icon, exact }) => {
        const active = exact ? pathname === href : pathname.startsWith(href);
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
