import { FlagIcon, MailIcon, MapPinIcon, PhoneIcon, StoreIcon, type LucideIcon } from "lucide-react";
import type { Metadata } from "next";
import type { ReactNode } from "react";
import Image from "next/image";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { PageHeader } from "@/components/ui/headings";
import { SITE_INFO } from "@/lib/site-info";

export const metadata: Metadata = {
  title: "Contact & support",
  description: "Get help with your account, your ads or a dealer website, report a problem, and stay safe when buying.",
};

const TIPS = [
  "Inspect the vehicle and its papers in person before any money changes hands.",
  "Never pay a deposit to hold a vehicle you have not seen.",
  "Check that the chassis number matches the registration certificate.",
  "Keep the conversation on MarketWave, where it can be reported.",
];

const HELP = [
  {
    q: "I didn't get the email to confirm my address",
    a: "Check your spam folder, then ask for a new one from your account page. Links work for 24 hours.",
  },
  {
    q: "My ad is waiting for review",
    a: "A new seller's first ad, and any ad our checks flag, is reviewed by a person before it goes live. You get a notification as soon as it is.",
  },
  {
    q: "My ad says it needs a slot",
    a: "You have used this month's free ads for that type of vehicle. Buy a slot from Billing, or wait until free ads reset on the 1st.",
  },
  {
    q: "How do I report an ad or a person?",
    a: "Use “Report this ad” on the ad page. Tell us what is wrong; our team reviews every report.",
  },
  {
    q: "I forgot my password",
    a: "Use “Forgot password?” on the sign-in page. We email a link to choose a new one, valid for 30 minutes.",
  },
];

type Channel = { icon: LucideIcon; title: string; body: ReactNode };

export default function ContactPage() {
  const channels: Channel[] = [
    {
      icon: MailIcon, title: "Email support",
      body: <>Write to <a href={`mailto:${SITE_INFO.supportEmail}`} className="font-semibold text-primary hover:underline">{SITE_INFO.supportEmail}</a>. We answer {SITE_INFO.hours.toLowerCase()}.</>,
    },
    SITE_INFO.phone ? {
      icon: PhoneIcon, title: "Call us",
      body: <a href={`tel:${SITE_INFO.phone.replace(/\s/g, "")}`} className="font-semibold text-primary hover:underline">{SITE_INFO.phone}</a>,
    } : null,
    {
      icon: FlagIcon, title: "Report a problem",
      body: <>Something wrong with an ad? Use <strong className="text-foreground">Report this ad</strong> on its page, and our team will look at it.</>,
    },
    {
      icon: StoreIcon, title: "For dealers",
      body: <>Help opening a store or building your website: email us, or <Link href="/dealers/join" className="font-semibold text-primary hover:underline">start here</Link>.</>,
    },
    SITE_INFO.address ? { icon: MapPinIcon, title: "Office", body: SITE_INFO.address } : null,
  ].filter((channel) => channel !== null);

  return (
    <>
      <PageHeader eyebrow="Contact & support" title="How can we help?"
        description="Questions about your account, your ads or a dealer website: most answers are below, and we are an email away." />

      <Container className="flex flex-col gap-16 pt-10 pb-16 sm:gap-24 sm:pt-14 sm:pb-24">
        <ul className="grid gap-px border bg-border sm:grid-cols-2 lg:grid-cols-3">
          {channels.map(({ icon: Icon, title, body }) => (
            <li key={title} className="flex flex-col gap-3 bg-background p-6">
              <Icon aria-hidden className="size-5 text-primary" />
              <h2 className="text-lg font-semibold tracking-tight">{title}</h2>
              <p className="text-sm text-muted-foreground">{body}</p>
            </li>
          ))}
        </ul>

        <section aria-labelledby="safety-title" className="grid items-center gap-10 lg:grid-cols-2 lg:gap-16">
          <div className="relative aspect-[4/3] overflow-hidden rounded-xl bg-night">
            <Image src="/images/safety.jpg" alt="A warning triangle on the road beside a stopped car" fill sizes="(min-width: 1024px) 50vw, 100vw" className="object-cover" />
          </div>
          <div className="flex flex-col gap-5">
            <p className="eyebrow">Stay safe</p>
            <h2 id="safety-title" className="title">Meet, inspect, then pay.</h2>
            <ul className="flex flex-col gap-3">
              {TIPS.map((tip) => (
                <li key={tip} className="flex items-baseline gap-3">
                  <span aria-hidden className="size-2 shrink-0 -translate-y-px bg-brand" />
                  {tip}
                </li>
              ))}
            </ul>
            <Button asChild variant="outline" className="w-fit"><Link href="/guides?category=safety">Read the safety guides</Link></Button>
          </div>
        </section>

        <section aria-labelledby="help-title" className="grid gap-8 lg:grid-cols-[1fr_1.4fr] lg:gap-16">
          <div>
            <p className="eyebrow">Help</p>
            <h2 id="help-title" className="title mt-3.5">Common questions</h2>
          </div>
          <div>
            {HELP.map((item, index) => (
              <details key={item.q} open={index === 0} className="group border-t last:border-b">
                <summary className="flex list-none items-center justify-between gap-4 py-5 font-semibold [&::-webkit-details-marker]:hidden">
                  {item.q}
                  <span aria-hidden className="text-xl leading-none font-medium text-primary group-open:hidden">+</span>
                  <span aria-hidden className="hidden text-xl leading-none font-medium text-primary group-open:inline">&minus;</span>
                </summary>
                <p className="max-w-2xl pb-5 text-[0.9375rem] text-muted-foreground">{item.a}</p>
              </details>
            ))}
          </div>
        </section>
      </Container>
    </>
  );
}
