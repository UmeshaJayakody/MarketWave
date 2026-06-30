import { MapPinIcon, SearchIcon, StoreIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { Suspense } from "react";
import { Button } from "@/components/ui/button";
import { Container } from "@/components/ui/container";
import { Input } from "@/components/ui/input";
import { Skeleton } from "@/components/ui/skeleton";
import { first } from "@/lib/listings/filters";
import { getDealerDirectory } from "@/lib/sites/server";
import { siteUrl } from "@/lib/tenancy";

const ROOT_DOMAIN = process.env.NEXT_PUBLIC_ROOT_DOMAIN ?? "localhost:3000";
const PROTOCOL = ROOT_DOMAIN.startsWith("localhost") ? "http" : "https";

export const metadata: Metadata = {
  title: "Vehicle dealers",
  description: "Find dealers near you and browse their stock on their own websites.",
};

export default function DealersPage(props: PageProps<"/dealers">) {
  return (
    <Container className="flex flex-col gap-6 py-10">
      <div className="flex flex-wrap items-end justify-between gap-4">
        <div>
          <h1 className="text-3xl font-bold tracking-tight">Dealers</h1>
          <p className="text-muted-foreground">Every dealer has their own website with their current stock.</p>
        </div>
        <Button asChild variant="accent"><Link href="/dealers/join"><StoreIcon /> Open your dealer website</Link></Button>
      </div>
      <Suspense fallback={<DirectorySkeleton />}>
        <Directory searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Directory({ searchParams }: Pick<PageProps<"/dealers">, "searchParams">) {
  const params = await searchParams;
  const q = first(params, "q");
  const dealers = await getDealerDirectory(q);
  return (
    <>
      <form role="search" className="flex max-w-xl gap-2">
        <div className="relative flex-1">
          <SearchIcon className="pointer-events-none absolute top-1/2 left-3 size-4 -translate-y-1/2 text-muted-foreground" />
          <Input name="q" defaultValue={q} aria-label="Search dealers" placeholder="Dealer name" className="pl-9" />
        </div>
        <Button type="submit">Search</Button>
      </form>
      {dealers.length === 0 ? (
        <p className="rounded-xl border border-dashed py-14 text-center text-muted-foreground">
          {q ? `No dealers match “${q}”.` : "No dealer websites yet. Be the first!"}
        </p>
      ) : (
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3">
          {dealers.map((dealer) => (
            <li key={dealer.id} className="group relative flex items-center gap-4 rounded-xl border bg-card p-4 shadow-sm transition hover:shadow-md">
              <span className="relative flex size-14 shrink-0 items-center justify-center overflow-hidden rounded-lg bg-primary/10 text-xl font-bold text-primary">
                {dealer.logoUrl ? <Image src={dealer.logoUrl} alt="" fill unoptimized sizes="56px" className="object-contain" /> : dealer.name.slice(0, 1)}
              </span>
              <div className="min-w-0">
                <a href={siteUrl(dealer.handle, ROOT_DOMAIN, PROTOCOL)} className="font-semibold after:absolute after:inset-0 group-hover:text-primary">{dealer.name}</a>
                {dealer.tagline && <p className="line-clamp-1 text-sm text-muted-foreground">{dealer.tagline}</p>}
                {dealer.city && <p className="flex items-center gap-1 text-xs text-muted-foreground"><MapPinIcon className="size-3" /> {dealer.city}</p>}
              </div>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}

function DirectorySkeleton() {
  return (
    <div className="grid gap-4 sm:grid-cols-2 lg:grid-cols-3" aria-busy>
      {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="h-24 rounded-xl" />)}
    </div>
  );
}
