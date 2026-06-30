import { BlocksIcon, GlobeIcon, PaletteIcon } from "lucide-react";
import type { Metadata } from "next";
import { JoinAsDealer } from "@/components/sites/join-as-dealer";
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
    <Container className="grid max-w-5xl gap-10 py-10 lg:grid-cols-[1fr_340px]">
      <div className="flex flex-col gap-6">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Open your dealer website</h1>
          <p className="text-muted-foreground">Takes about two minutes. Nothing is public until you publish.</p>
        </div>
        <JoinAsDealer />
      </div>
      <aside className="flex flex-col gap-4">
        {BENEFITS.map(({ icon: Icon, title, body }) => (
          <div key={title} className="flex gap-3 rounded-xl border bg-card p-4">
            <Icon className="mt-0.5 size-5 shrink-0 text-primary" />
            <div>
              <p className="font-semibold">{title}</p>
              <p className="text-sm text-muted-foreground">{body}</p>
            </div>
          </div>
        ))}
      </aside>
    </Container>
  );
}
