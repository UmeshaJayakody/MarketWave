"use client";

import { MenuIcon } from "lucide-react";
import { useState, type MouseEvent } from "react";
import { Button } from "@/components/ui/button";
import { Sheet, SheetContent, SheetDescription, SheetTitle, SheetTrigger } from "@/components/ui/sheet";
import { MobileNav } from "./main-nav";
import { MobileAccountLinks } from "./mobile-account-links";
import { ThemeToggle } from "./theme-toggle";

/** The phone menu. It closes when a link in it is followed, not only with the close button. */
export function MobileMenu() {
  const [open, setOpen] = useState(false);
  const closeOnLink = (event: MouseEvent<HTMLElement>) => {
    if ((event.target as HTMLElement).closest("a")) setOpen(false);
  };

  return (
    <Sheet open={open} onOpenChange={setOpen}>
      <SheetTrigger asChild>
        <Button variant="ghost" size="icon" className="lg:hidden" aria-label="Open menu">
          <MenuIcon />
        </Button>
      </SheetTrigger>
      <SheetContent className="gap-0">
        <SheetTitle className="caps pb-1 text-muted-foreground">Menu</SheetTitle>
        <SheetDescription className="sr-only">Sections of MarketWave and your account</SheetDescription>
        <nav aria-label="Mobile" className="mt-3 flex flex-col" onClick={closeOnLink}>
          <MobileNav />
          <MobileAccountLinks />
        </nav>
        <div className="mt-auto flex items-center justify-between border-t pt-4 text-sm">
          <span className="text-muted-foreground">Appearance</span>
          <ThemeToggle />
        </div>
      </SheetContent>
    </Sheet>
  );
}
