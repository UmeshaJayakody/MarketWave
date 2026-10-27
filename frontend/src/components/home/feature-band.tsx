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

/** The dark band about MarketWave's price tools, beside the night photo of a G-Class. */
export function FeatureBand() {
  return (
    <section aria-labelledby="tools-title"
      className="night hairline-brand glow-brand relative isolate overflow-hidden py-16 [--glow-x:85%] [--glow-y:30%] sm:py-24">
      <Container className="grid items-center gap-12 lg:grid-cols-[1.1fr_0.9fr] lg:gap-20">
        <div>
          <p className="eyebrow">Buy and sell with numbers</p>
          <h2 id="tools-title" className="title mt-3.5">Know the price<br />before you deal.</h2>
          <p className="mt-5 max-w-lg text-night-subtle">
            Prices come from comparable vehicles on MarketWave, adjusted for year and mileage.
          </p>
          <ul className="mt-10 border-t">
            {TOOLS.map((tool, index) => (
              <li key={tool.title} className="border-b">
                <Link href={tool.href} className="group grid grid-cols-[2.5rem_1fr_auto] items-start gap-x-4 py-5">
                  <span className="pt-0.5 font-mono text-xs text-brand tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <span className="flex flex-col gap-1.5">
                    <span className="text-lg font-semibold tracking-tight">{tool.title}</span>
                    <span className="text-sm text-night-muted">{tool.body}</span>
                  </span>
                  <ArrowRightIcon className="mt-1 size-5 text-night-muted transition group-hover:translate-x-1 group-hover:text-brand" />
                </Link>
              </li>
            ))}
          </ul>
        </div>
        <div className="relative mx-auto aspect-[4/5] w-full max-w-md overflow-hidden lg:max-w-none">
          <Image src="/images/feature/night-drive.jpg" alt="A black Mercedes-Benz G-Class driving through the city at night"
            fill sizes="(min-width: 1024px) 40vw, 100vw" className="object-cover" />
        </div>
      </Container>
    </section>
  );
}
