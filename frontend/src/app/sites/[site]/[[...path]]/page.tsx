import { Suspense } from "react";
import { Skeleton } from "@/components/ui/skeleton";

/**
 * Renders a dealer's website. Reached only through the rewrite in proxy.ts, from
 * {handle}.<root-domain>/... or <root-domain>/s/{handle}/...
 *
 * The params are awaited inside <Suspense> so Next.js can serve a shared App Shell for any
 * dealer instantly and cache each dealer page after its first render (ISR with Cache
 * Components). The block renderer and published site document come in the dealer-sites phase.
 */
export default function DealerSitePage(props: PageProps<"/sites/[site]/[[...path]]">) {
  return (
    <Suspense fallback={<SiteSkeleton />}>
      <DealerSite params={props.params} />
    </Suspense>
  );
}

async function DealerSite({ params }: Pick<PageProps<"/sites/[site]/[[...path]]">, "params">) {
  const { site, path } = await params;
  const page = path?.join("/") ?? "";

  return (
    <main className="flex flex-1 flex-col items-center justify-center gap-3 p-10 text-center">
      <p className="text-sm uppercase tracking-widest text-muted-foreground">Dealer website</p>
      <h1 className="text-4xl font-bold">{site}</h1>
      <p className="text-muted-foreground">Page: /{page}</p>
    </main>
  );
}

function SiteSkeleton() {
  return (
    <div className="flex flex-1 flex-col gap-4 p-10">
      <Skeleton className="h-48 w-full" />
      <Skeleton className="h-8 w-1/3" />
      <Skeleton className="h-4 w-1/2" />
    </div>
  );
}
