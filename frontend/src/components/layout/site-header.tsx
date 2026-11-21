import { PlusIcon } from "lucide-react";
import Link from "next/link";
import { Suspense } from "react";
import { AssistantButton } from "@/components/assistant/assistant-panel";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { HeaderInbox } from "./header-inbox";
import { HeaderScroll } from "./header-scroll";
import { Logo } from "./logo";
import { MainNav, MainNavLinks } from "./main-nav";
import { MobileMenu } from "./mobile-menu";
import { ThemeToggle } from "./theme-toggle";
import { UserMenu } from "./user-menu";

/**
 * The bar on every marketplace page: white in light mode, near-black in dark mode. Over the
 * home hero it floats, see-through, until the page scrolls (globals.css, `data-hero-overlay`).
 */
export function SiteHeader() {
  return (
    <header data-site-header
      className="sticky top-0 z-40 border-b bg-background/90 text-foreground backdrop-blur-md transition-[background-color,border-color] duration-300">
      <HeaderScroll />
      {/* With the 1px border the header is exactly --header-h, which the hero and full-height pages subtract. */}
      <Container className="flex h-[calc(var(--header-h)-1px)] items-center gap-3 lg:gap-10">
        <Logo />
        <Suspense fallback={<MainNavLinks pathname="" className="hidden lg:flex" />}>
          <MainNav className="hidden lg:flex" />
        </Suspense>

        <div className="ml-auto flex items-center gap-1">
          <AssistantButton />
          {/* Phones reach messages and notifications from the menu; the space stays reserved. */}
          <div className="hidden items-center gap-1 sm:flex">
            <HeaderInbox />
            <ThemeToggle />
          </div>
          <UserMenu />
          <Button size="sm" asChild className="ml-1 max-sm:size-10 max-sm:px-0">
            <Link href="/sell" aria-label="Post an ad">
              <PlusIcon />
              <span className="hidden sm:inline">Post an ad</span>
            </Link>
          </Button>
          <MobileMenu />
        </div>
      </Container>
    </header>
  );
}
