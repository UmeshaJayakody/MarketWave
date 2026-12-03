import Image from "next/image";
import { LogoMark } from "@/components/layout/logo";

/**
 * A dealer website in a browser frame, drawn in markup (no screenshot to go stale): what a
 * store on the MarketWave template looks like. Decorative; the copy next to it says the same.
 */
export function DealerSitePreview() {
  return (
    <div aria-hidden className="day overflow-hidden border border-border-strong bg-background shadow-overlay select-none">
      <div className="flex h-9 items-center gap-3 border-b bg-subtle px-3">
        <span className="flex gap-1.5">
          {[0, 1, 2].map((dot) => <span key={dot} className="size-2.5 rounded-full bg-border-strong" />)}
        </span>
        <span className="truncate border bg-background px-3 py-0.5 font-mono text-[0.7rem] text-muted-foreground">
          colombo-prestige.marketwave.lk
        </span>
      </div>

      <div className="flex h-10 items-center justify-between border-b px-4 text-[0.7rem]">
        <span className="flex items-center gap-2 font-bold">
          <span className="grid size-5 place-items-center bg-primary text-[0.55rem] text-primary-foreground">CP</span>
          Colombo Prestige Motors
        </span>
        <span className="hidden gap-4 text-muted-foreground sm:flex">
          <span className="text-foreground">Home</span><span>Our stock</span><span>About</span><span>Contact</span>
        </span>
      </div>

      <div className="night relative isolate h-36 overflow-hidden sm:h-44">
        <Image src="/images/dealers/car-carrier.jpg" alt="" fill sizes="(min-width: 1024px) 560px, 100vw" className="-z-10 object-cover object-[70%_58%] opacity-80" />
        <div className="absolute inset-0 -z-10 bg-[linear-gradient(90deg,rgb(6_6_7/0.9),rgb(6_6_7/0.2))]" />
        <div className="flex h-full flex-col justify-center gap-1.5 px-5">
          <span className="text-[0.55rem] font-bold tracking-[0.14em] text-brand uppercase">Colombo</span>
          <span className="max-w-[16rem] text-lg leading-tight font-bold tracking-tight">Performance and luxury, inspected to the last bolt</span>
          <span className="mt-1 w-fit bg-brand px-2.5 py-1 text-[0.6rem] font-semibold text-brand-foreground">See our stock</span>
        </div>
      </div>

      <div className="grid grid-cols-3 gap-2 p-4">
        {["types/cars.jpg", "types/suvs.jpg", "hero/car.jpg"].map((photo) => (
          <div key={photo} className="flex flex-col gap-1.5">
            <div className="relative aspect-[4/3] overflow-hidden bg-subtle">
              <Image src={`/images/${photo}`} alt="" fill sizes="180px" className="object-cover" />
            </div>
            <span className="h-1.5 w-4/5 bg-border-strong" />
            <span className="h-1.5 w-1/2 bg-border" />
          </div>
        ))}
      </div>

      <div className="flex items-center justify-between border-t bg-subtle px-4 py-2 text-[0.6rem] text-muted-foreground">
        <span>Open today 8:30 to 18:00</span>
        <span className="flex items-center gap-1"><LogoMark className="size-3 text-brand" /> MarketWave</span>
      </div>
    </div>
  );
}
