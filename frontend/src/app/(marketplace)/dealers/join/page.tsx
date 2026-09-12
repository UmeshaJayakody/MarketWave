import { BlocksIcon, GlobeIcon, PaletteIcon } from "lucide-react";
import type { Metadata } from "next";
import { JoinAsDealer } from "@/components/sites/join-as-dealer";
import { BackLink } from "@/components/ui/back-link";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";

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
      <PageHeader eyebrow="For dealers" title="Open your dealer website" width="max-w-6xl"
        back={<BackLink href="/dealers">All dealers</BackLink>}
        description="Takes about two minutes. Nothing is public until you publish." />
      <Container className="grid max-w-6xl gap-10 pt-8 pb-16 sm:pt-10 lg:grid-cols-[1fr_340px]">
        <JoinAsDealer />
        <aside className="flex flex-col border-t lg:self-start">
          {BENEFITS.map(({ icon: Icon, title, body }, index) => (
            <div key={title} className="grid grid-cols-[44px_1fr] gap-y-1 border-b py-5">
              <span className="row-span-2 font-mono text-sm text-primary tabular-nums">{String(index + 1).padStart(2, "0")}</span>
              <p className="flex items-center gap-2 font-semibold"><Icon className="size-4 text-muted-foreground" /> {title}</p>
              <p className="text-sm text-muted-foreground">{body}</p>
            </div>
          ))}
        </aside>
      </Container>
    </>
  );
}
