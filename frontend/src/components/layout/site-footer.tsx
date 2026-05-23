import Link from "next/link";
import { Container } from "@/components/ui/container";
import { Logo } from "./logo";

const COLUMNS = [
  {
    title: "Buy",
    links: [
      { href: "/vehicles", label: "Browse vehicles" },
      { href: "/wanted/new", label: "Post a wanted request" },
      { href: "/dealers", label: "Find a dealer" },
    ],
  },
  {
    title: "Sell",
    links: [
      { href: "/sell", label: "Post an ad" },
      { href: "/dealers/join", label: "Open your dealer website" },
      { href: "/pricing", label: "Pricing" },
    ],
  },
  {
    title: "MarketWave",
    links: [
      { href: "/about", label: "About" },
      { href: "/blog", label: "Reviews & guides" },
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
    <footer className="mt-auto border-t bg-muted/40">
      <Container className="grid gap-10 py-12 md:grid-cols-[1.5fr_repeat(4,1fr)]">
        <div className="flex flex-col gap-3">
          <Logo />
          <p className="max-w-xs text-sm text-muted-foreground">
            The vehicle marketplace where every dealer gets their own website.
          </p>
        </div>
        {COLUMNS.map((column) => (
          <div key={column.title} className="flex flex-col gap-3">
            <h2 className="text-sm font-semibold">{column.title}</h2>
            <ul className="flex flex-col gap-2 text-sm text-muted-foreground">
              {column.links.map((link) => (
                <li key={link.href}>
                  <Link href={link.href} className="hover:text-foreground">
                    {link.label}
                  </Link>
                </li>
              ))}
            </ul>
          </div>
        ))}
      </Container>
    </footer>
  );
}
