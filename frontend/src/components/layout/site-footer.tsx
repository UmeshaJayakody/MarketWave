import Link from "next/link";
import { Container } from "@/components/ui/container";
import { Logo } from "./logo";

const COLUMNS = [
  {
    title: "Buy",
    links: [
      { href: "/vehicles", label: "Browse vehicles" },
      { href: "/compare", label: "Compare vehicles" },
      { href: "/auctions", label: "Auctions" },
      { href: "/wanted/new", label: "Post a wanted request" },
      { href: "/dealers", label: "Find a dealer" },
      { href: "/rentals", label: "Rent a vehicle" },
      { href: "/trips", label: "Plan a group trip" },
      { href: "/stations/ev-charging", label: "Find an EV charger" },
      { href: "/stations/service", label: "Book a service or wash" },
    ],
  },
  {
    title: "Sell",
    links: [
      { href: "/sell", label: "Post an ad" },
      { href: "/dealers/join", label: "Open your dealer website" },
      { href: "/account/rentals", label: "Rent out your vehicle or bus" },
      { href: "/account/stations/new", label: "List your station" },
      { href: "/pricing", label: "Pricing" },
    ],
  },
  {
    title: "MarketWave",
    links: [
      { href: "/about", label: "About" },
      { href: "/guides", label: "Reviews & guides" },
      { href: "/contact", label: "Contact & support" },
    ],
  },
  {
    title: "Legal",
    links: [
      { href: "/terms", label: "Terms of service" },
      { href: "/privacy", label: "Privacy policy" },
    ],
  },
];

export function SiteFooter() {
  return (
    <footer className="night hairline-brand mt-auto">
      <Container className="flex flex-col gap-10 pt-16 pb-7">
        <div className="grid grid-cols-2 gap-8 md:grid-cols-[1.6fr_repeat(4,1fr)]">
          <div className="col-span-2 flex max-w-xs flex-col gap-3 md:col-span-1">
            <Logo />
            <p className="text-sm text-muted-foreground">The vehicle marketplace where every dealer gets their own website.</p>
          </div>
          {COLUMNS.map((column) => (
            <div key={column.title} className="flex flex-col gap-3.5">
              <h2 className="caps">{column.title}</h2>
              <ul className="flex flex-col gap-2.5 text-sm text-muted-foreground">
                {column.links.map((link) => (
                  <li key={link.href}>
                    <Link href={link.href} className="transition-colors hover:text-foreground">
                      {link.label}
                    </Link>
                  </li>
                ))}
              </ul>
            </div>
          ))}
        </div>
        <div className="flex flex-wrap justify-between gap-3 border-t pt-6 text-xs text-muted-foreground">
          <span>&copy; MarketWave. All rights reserved.</span>
          <span>Sri Lanka &middot; LKR</span>
        </div>
      </Container>
    </footer>
  );
}
