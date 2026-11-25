import { ArrowRightIcon } from "lucide-react";
import Image from "next/image";
import Link from "next/link";
import { Container } from "@/components/ui/container";

const TOOLS = [
  {
    title: "Price check on every ad",
    body: "“Good price: 12% below similar ads”, with the range similar vehicles are listed for and the model's price history.",
    href: "/vehicles",
  },
  {
    title: "My Garage",
    body: "Add the vehicle you own and see what it would sell for today, from similar ads listed now.",
    href: "/account/garage",
  },
  {
    title: "Wanted requests",
    body: "Post what you are looking for. New ads that fit are matched to you, and sellers can offer theirs.",
    href: "/wanted",
  },
];

/** The band about MarketWave's price tools, beside a photo of a G-Class: by day in the light theme, at night in the dark. */
export function FeatureBand() {
  return (
    <section aria-labelledby="tools-title"
      className="photo-band hairline-brand dark:glow-brand relative isolate overflow-hidden py-16 [--glow-x:85%] [--glow-y:30%] sm:py-24">
      <Container className="grid items-center gap-12 lg:grid-cols-[1.1fr_0.9fr] lg:gap-20">
        <div>
          <p className="eyebrow">Buy and sell with numbers</p>
          <h2 id="tools-title" className="title mt-3.5">Know the price<br />before you deal.</h2>
          <p className="mt-5 max-w-lg text-muted-foreground dark:text-night-subtle">
            Prices come from comparable vehicles on MarketWave, adjusted for year and mileage.
          </p>
          <ul className="mt-10 border-t">
            {TOOLS.map((tool, index) => (
              <li key={tool.title} className="border-b">
                <Link href={tool.href} className="group grid grid-cols-[2.5rem_1fr_auto] items-start gap-x-4 py-5">
                  <span className="pt-0.5 font-mono text-xs text-primary-text tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <span className="flex flex-col gap-1.5">
                    <span className="text-lg font-semibold tracking-tight">{tool.title}</span>
                    <span className="text-sm text-muted-foreground dark:text-night-muted">{tool.body}</span>
                  </span>
                  <ArrowRightIcon className="mt-1 size-5 text-muted-foreground transition group-hover:translate-x-1 group-hover:text-primary-text dark:text-night-muted dark:group-hover:text-brand" />
                </Link>
              </li>
            ))}
          </ul>
        </div>
        <div className="relative mx-auto aspect-[4/5] w-full max-w-md overflow-hidden lg:max-w-none">
          <Image src="/images/feature/day-drive.jpg" alt="A black Mercedes-Benz G-Class driving past office buildings in daylight"
            fill sizes="(min-width: 1024px) 40vw, 100vw" className="object-cover dark:hidden" />
          <Image src="/images/feature/night-drive.jpg" alt="A black Mercedes-Benz G-Class driving through the city at night"
            fill sizes="(min-width: 1024px) 40vw, 100vw" className="hidden object-cover dark:block" />
        </div>
      </Container>
    </section>
  );
}
