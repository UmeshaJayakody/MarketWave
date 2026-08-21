import Image from "next/image";
import Link from "next/link";
import { Logo } from "@/components/layout/logo";
import { Button } from "@/components/ui/button";

export default function NotFound() {
  return (
    <main className="night relative isolate flex flex-1 flex-col overflow-hidden">
      <Image src="/images/silhouette.jpg" alt="" fill sizes="100vw" className="-z-10 object-cover opacity-70" />
      <div className="p-6 sm:px-10">
        <Logo />
      </div>
      <div className="flex flex-1 flex-col justify-center gap-5 px-6 pb-20 sm:px-10">
        <p className="eyebrow">Error 404 &middot; Wrong turn</p>
        <h1 className="max-w-4xl text-[clamp(2.75rem,1.4rem+5vw,5.5rem)] leading-[0.95] font-bold tracking-[-0.05em]">We couldn&apos;t find that page</h1>
        <p className="max-w-md text-muted-foreground">It may have been sold, removed, or the link is mistyped.</p>
        <div className="flex flex-wrap gap-3">
          <Button asChild size="lg"><Link href="/">Back to MarketWave</Link></Button>
          <Button asChild size="lg" variant="outline"><Link href="/vehicles">Browse vehicles</Link></Button>
        </div>
      </div>
    </main>
  );
}
