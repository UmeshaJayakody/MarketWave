import { MapPinIcon, SearchIcon, StoreIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { LogoMark } from "@/components/layout/logo";
import { LogoLoader } from "@/components/layout/logo-loader";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { Input } from "@/components/ui/input";
import { Figures, PhotoHero } from "@/components/ui/photo-hero";
import { first } from "@/lib/listings/filters";
import { getDealerDirectory } from "@/lib/sites/server";
import { siteUrl } from "@/lib/tenancy";
import type { StoreCard } from "@/lib/sites/types";
import { cn } from "@/lib/utils";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";
/** The address people see: "colombo-prestige.marketwave.lk". */
const HOST = ROOT_DOMAIN.replace(/:\d+$/, "");

export const metadata: Metadata = {
  title: "Vehicle dealers",
  description: "Find dealers near you and browse their stock on their own websites.",
};

export default function DealersPage(props: PageProps<"/dealers">) {
  return (
    <>
      <PhotoHero id="dealers-title" image="/images/dealers/car-carrier.jpg"
        alt="A car carrier loaded with sports cars on a motorway at sunset" focus="68% 55%" side="left" compact
        eyebrow={<p className="eyebrow">Find a dealer</p>} title="Dealers"
        lead="Every dealer has their own website with their current stock."
        figures={<Suspense fallback={<DealerFigures dealers={null} />}><DealerFiguresLoaded /></Suspense>}
        actions={<Button asChild size="lg"><Link href="/dealers/join"><StoreIcon /> Open your dealer website</Link></Button>} />
      <Container className="flex flex-col gap-8 pt-8 pb-16 sm:pt-10">
        <Suspense fallback={<LogoLoader className="min-h-[50vh]" />}>
          <Directory searchParams={props.searchParams} />
        </Suspense>
      </Container>
    </>
  );
}

async function DealerFiguresLoaded() {
  return <DealerFigures dealers={await getDealerDirectory()} />;
}

/** How many dealers have a website, and in how many towns. */
function DealerFigures({ dealers }: { dealers: StoreCard[] | null }) {
  const towns = dealers && new Set(dealers.map((dealer) => dealer.city?.trim().toLowerCase()).filter(Boolean)).size;
  return (
    <Figures items={[
      { value: dealers?.length, label: "Dealer websites" },
      { value: towns, label: "Towns" },
    ]} />
  );
}

async function Directory({ searchParams }: Pick<PageProps<"/dealers">, "searchParams">) {
  const params = await searchParams;
  const q = first(params, "q");
  const dealers = await getDealerDirectory(q);
  return (
    <>
      <div className="flex flex-wrap items-center justify-between gap-4">
        <form role="search" className="flex w-full max-w-xl">
          <div className="relative flex-1">
            <SearchIcon className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
            <Input name="q" defaultValue={q} aria-label="Search dealers" placeholder="Dealer name" className="pl-9" />
          </div>
          <Button type="submit" className="shrink-0">Search</Button>
        </form>
        {dealers.length > 0 && (
          <p className="text-sm text-muted-foreground tabular-nums">
            {dealers.length} {dealers.length === 1 ? "dealer" : "dealers"}{q && <> matching “{q}”</>}
          </p>
        )}
      </div>
      {dealers.length === 0 ? (
        <EmptyState icon={<StoreIcon />} title={q ? `No dealers match “${q}”` : "No dealer websites yet"}
          action={q ? <Button variant="outline" asChild><Link href="/dealers">Show all dealers</Link></Button> : undefined}>
          {q ? "Try part of the name, or browse them all." : "Be the first: open yours in a couple of minutes."}
        </EmptyState>
      ) : (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {dealers.map((dealer) => <li key={dealer.id}><DealerCard dealer={dealer} /></li>)}
        </ul>
      )}
    </>
  );
}

/** A dealer's cover photo with their logo on its edge; the whole card opens their website. */
function DealerCard({ dealer }: { dealer: StoreCard }) {
  return (
    <article className="group relative flex h-full flex-col border bg-card transition-colors hover:border-foreground">
      <div className="relative aspect-[16/9] overflow-hidden bg-subtle">
        {dealer.coverUrl ? (
          <Image src={dealer.coverUrl} alt="" fill unoptimized sizes="(min-width: 1024px) 400px, (min-width: 640px) 50vw, 100vw"
            className="object-cover transition-transform duration-500 motion-safe:group-hover:scale-[1.03]" />
        ) : (
          <span className="night grid size-full place-items-center">
            <LogoMark className="size-10 text-brand/30" />
          </span>
        )}
      </div>
      <div className="flex flex-1 items-start gap-4 p-5">
        <span className={cn("relative -mt-12 flex size-16 shrink-0 items-center justify-center overflow-hidden border-2 border-card text-2xl font-bold",
          dealer.logoUrl ? "bg-card" : "bg-foreground text-background")}>
          {dealer.logoUrl ? <Image src={dealer.logoUrl} alt="" fill unoptimized sizes="64px" className="object-contain p-1" /> : dealer.name.slice(0, 1)}
        </span>
        <div className="flex min-w-0 flex-col gap-1">
          <h2 className="text-lg leading-tight font-bold tracking-tight">
            <a href={siteUrl(dealer.handle, ROOT_DOMAIN, PROTOCOL)} className="after:absolute after:inset-0 group-hover:text-primary">{dealer.name}</a>
          </h2>
          {dealer.tagline && <p className="line-clamp-2 text-sm text-muted-foreground">{dealer.tagline}</p>}
          <p className="mt-1 flex flex-wrap items-center gap-x-3 gap-y-1 text-xs text-muted-foreground">
            {dealer.city && <span className="flex items-center gap-1"><MapPinIcon className="size-3" /> {dealer.city}</span>}
            <span className="truncate font-mono">{dealer.handle}.{HOST}</span>
          </p>
        </div>
      </div>
    </article>
  );
}
