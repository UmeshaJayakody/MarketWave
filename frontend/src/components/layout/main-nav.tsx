"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";

export const NAV = [
  { href: "/vehicles", label: "Vehicles" },
  { href: "/auctions", label: "Auctions" },
  { href: "/dealers", label: "Dealers" },
  { href: "/rentals", label: "Rentals" },
  { href: "/trips", label: "Trips" },
  { href: "/stations", label: "Stations" },
  { href: "/wanted", label: "Wanted" },
  { href: "/guides", label: "Reviews & guides" },
];

const isCurrent = (pathname: string, href: string) => pathname === href || pathname.startsWith(`${href}/`);

/** The marketplace sections, the current one marked. Desktop: a row in the header. */
export function MainNav({ className }: { className?: string }) {
  return <MainNavLinks pathname={usePathname()} className={className} />;
}

/** Also the Suspense fallback (nothing marked) on dynamic routes, where the path is only known at request time. */
export function MainNavLinks({ pathname, className }: { pathname: string; className?: string }) {
  return (
    <nav aria-label="Main" className={cn("h-full items-stretch gap-7 text-sm font-medium", className)}>
      {NAV.map((item) => (
        <Link
          key={item.href}
          href={item.href}
          aria-current={isCurrent(pathname, item.href) ? "page" : undefined}
          className="relative flex items-center text-muted-foreground transition-colors after:absolute after:inset-x-0 after:bottom-0 after:h-0.5 after:bg-brand after:opacity-0 after:transition-opacity hover:text-foreground aria-[current=page]:text-foreground aria-[current=page]:after:opacity-100"
        >
          {item.label}
        </Link>
      ))}
    </nav>
  );
}

/** Phones: the same sections as large rows in the menu sheet. */
export function MobileNav() {
  const pathname = usePathname();
  return (
    <>
      {NAV.map((item) => (
        <Link
          key={item.href}
          href={item.href}
          aria-current={isCurrent(pathname, item.href) ? "page" : undefined}
          className="border-b py-3 text-lg font-semibold tracking-tight aria-[current=page]:text-primary"
        >
          {item.label}
        </Link>
      ))}
    </>
  );
}
