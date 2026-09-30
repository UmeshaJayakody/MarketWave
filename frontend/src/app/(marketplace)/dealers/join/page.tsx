import { BlocksIcon, GlobeIcon, PaletteIcon } from "lucide-react";
import type { Metadata } from "next";
import { DealerSitePreview } from "@/components/home/dealer-site-preview";
import { JoinAsDealer } from "@/components/sites/join-as-dealer";
import { BackLink } from "@/components/ui/back-link";
import { Container } from "@/components/ui/container";

export const metadata: Metadata = {
  title: "Open your dealer website",
  description: "Get your own branded website for your dealership, with your stock always up to date. Free to start.",
};

const BENEFITS = [
  { icon: GlobeIcon, title: "Your own address", body: "yourname.marketwave.lk, ready the minute you open your store." },
  { icon: BlocksIcon, title: "Drag-and-drop pages", body: "Banners, stock, team, FAQs, finance calculator: arrange them your way." },
  { icon: PaletteIcon, title: "Your brand", body: "Your colours, fonts and logo. Your ads appear on your site automatically." },
];

export default function JoinPage() {
  return (
    <>
      <section aria-labelledby="join-title" className="night hairline-brand glow-brand relative isolate overflow-hidden [--glow-x:78%] [--glow-y:55%]">
        <Container className="grid max-w-6xl items-center gap-10 py-10 sm:py-14 lg:grid-cols-[1fr_1.05fr] lg:gap-14 lg:py-16">
          <div className="flex flex-col gap-5">
            <BackLink href="/dealers">All dealers</BackLink>
            <div className="flex flex-col gap-3">
              <p className="eyebrow">For dealers</p>
              <h1 id="join-title" className="title">Open your dealer website</h1>
              <p className="max-w-lg text-night-subtle">Takes about two minutes. Nothing is public until you publish.</p>
            </div>
            <ol className="flex flex-col border-t">
              {BENEFITS.map(({ icon: Icon, title, body }, index) => (
                <li key={title} className="grid grid-cols-[40px_1fr] gap-y-0.5 border-b py-3.5">
                  <span className="row-span-2 font-mono text-sm text-brand tabular-nums">{String(index + 1).padStart(2, "0")}</span>
                  <p className="flex items-center gap-2 font-semibold"><Icon aria-hidden className="size-4 text-muted-foreground" /> {title}</p>
                  <p className="text-sm text-muted-foreground">{body}</p>
                </li>
              ))}
            </ol>
          </div>
          {/* A picture of the result; on phones the form matters more, so it starts lower. */}
          <div className="hidden md:block">
            <DealerSitePreview />
          </div>
        </Container>
      </section>
      <Container className="max-w-4xl pt-10 pb-16 sm:pt-12">
        <JoinAsDealer />
      </Container>
    </>
  );
}
