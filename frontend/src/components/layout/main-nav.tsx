"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { cn } from "@/lib/utils";

export const NAV = [
  { href: "/vehicles", label: "Vehicles" },
  { href: "/auctions", label: "Auctions" },
  { href: "/dealers", label: "Dealers" },
  { href: "/wanted", label: "Wanted" },
  { href: "/blog", label: "Reviews & guides" },
];

const isCurrent = (pathname: string, href: string) => pathname === href || pathname.startsWith(`${href}/`);

/** The marketplace sections, the current one marked. Desktop: a row in the header. */
export function MainNav({ className }: { className?: string }) {
  return <MainNavLinks pathname={usePathname()} className={className} />;
}

/** Also the Suspense fallback (nothing marked) on dynamic routes, where the path is only known at request time. */
export function MainNavLinks({ pathname, className }: { pathname: string; className?: string }) {
  return (
    <nav aria-label="Main" className={cn("items-center gap-7 text-sm font-medium", className)}>
      {NAV.map((item) => (
        <Link
          key={item.href}
          href={item.href}
          aria-current={isCurrent(pathname, item.href) ? "page" : undefined}
          className="text-muted-foreground transition-colors hover:text-foreground aria-[current=page]:text-foreground"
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
