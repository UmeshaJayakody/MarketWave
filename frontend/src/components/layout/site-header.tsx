import { MenuIcon, PlusIcon } from "lucide-react";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { HeaderInbox } from "./header-inbox";
import { Logo } from "./logo";
import { MobileAccountLinks } from "./mobile-account-links";
import { ThemeToggle } from "./theme-toggle";
import { UserMenu } from "./user-menu";

const NAV = [
  { href: "/vehicles", label: "Vehicles" },
  { href: "/auctions", label: "Auctions" },
  { href: "/dealers", label: "Dealers" },
  { href: "/wanted", label: "Wanted" },
  { href: "/blog", label: "Reviews & guides" },
];

export function SiteHeader() {
  return (
    <header className="sticky top-0 z-40 border-b bg-background/85 backdrop-blur supports-[backdrop-filter]:bg-background/70">
      <Container className="flex h-16 items-center gap-2 sm:gap-6">
        <Logo />

        <nav aria-label="Main" className="hidden items-center gap-1 md:flex">
          {NAV.map((item) => (
            <Button key={item.href} variant="ghost" size="sm" asChild>
              <Link href={item.href}>{item.label}</Link>
            </Button>
          ))}
        </nav>

        <div className="ml-auto flex items-center sm:gap-2">
          <HeaderInbox />
          <div className="hidden sm:block">
            <ThemeToggle />
          </div>
          <UserMenu />
          <Button variant="accent" size="sm" asChild>
            <Link href="/sell" aria-label="Post an ad">
              <PlusIcon />
              <span className="hidden sm:inline">Post an ad</span>
            </Link>
          </Button>

          <Sheet>
            <SheetTrigger asChild>
              <Button variant="ghost" size="icon" className="md:hidden" aria-label="Open menu">
                <MenuIcon />
              </Button>
            </SheetTrigger>
            <SheetContent>
              <SheetTitle>Menu</SheetTitle>
              <nav aria-label="Mobile" className="flex flex-col gap-1">
                {NAV.map((item) => (
                  <Link key={item.href} href={item.href} className="rounded-md px-3 py-2 text-base hover:bg-muted">
                    {item.label}
                  </Link>
                ))}
                <MobileAccountLinks />
              </nav>
              <div className="mt-2 flex items-center justify-between border-t px-3 pt-4 text-sm sm:hidden">
                <span>Appearance</span>
                <ThemeToggle />
              </div>
            </SheetContent>
          </Sheet>
        </div>
      </Container>
    </header>
  );
}
