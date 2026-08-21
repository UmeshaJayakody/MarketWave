import { MenuIcon, PlusIcon } from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { Sheet, SheetContent, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { HeaderInbox } from "./header-inbox";
import { Logo } from "./logo";
import { MainNav, MainNavLinks, MobileNav } from "./main-nav";
import { MobileAccountLinks } from "./mobile-account-links";
import { ThemeToggle } from "./theme-toggle";
import { UserMenu } from "./user-menu";

/** The dark bar on every marketplace page, in both themes. */
export function SiteHeader() {
  return (
    <header className="night sticky top-0 z-40 border-b">
      <Container className="flex h-[68px] items-center gap-3 lg:gap-9">
        <Logo />
        <Suspense fallback={<MainNavLinks pathname="" className="hidden lg:flex" />}>
          <MainNav className="hidden lg:flex" />
        </Suspense>

        <div className="ml-auto flex items-center gap-1">
          <HeaderInbox />
          <div className="hidden sm:block">
            <ThemeToggle />
          </div>
          <UserMenu />
          <Button size="sm" asChild className="ml-1">
            <Link href="/sell" aria-label="Post an ad">
              <PlusIcon />
              <span className="hidden sm:inline">Post an ad</span>
            </Link>
          </Button>

          <Sheet>
            <SheetTrigger asChild>
              <Button variant="ghost" size="icon" className="lg:hidden" aria-label="Open menu">
                <MenuIcon />
              </Button>
            </SheetTrigger>
            <SheetContent className="night gap-0">
              <SheetTitle className="caps pb-4 text-muted-foreground">Menu</SheetTitle>
              <nav aria-label="Mobile" className="flex flex-col">
                <MobileNav />
                <MobileAccountLinks />
              </nav>
              <div className="mt-auto flex items-center justify-between border-t pt-4 text-sm">
                <span className="text-muted-foreground">Appearance</span>
                <ThemeToggle />
              </div>
            </SheetContent>
          </Sheet>
        </div>
      </Container>
    </header>
  );
}
