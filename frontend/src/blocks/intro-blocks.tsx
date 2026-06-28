import Image from "next/image";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { Section } from "./section";
import { items, num, siteHref, str, type BlockRenderProps } from "./types";

export function HeroBlock({ block, context, index }: BlockRenderProps) {
  const { props } = block;
  const image = str(props, "image");
  const center = str(props, "align") === "center";
  const Heading = index === 0 ? "h1" : "h2";
  const primaryLabel = str(props, "primaryLabel");
  const secondaryLabel = str(props, "secondaryLabel");

  return (
    <section
      className={cn(
        "relative isolate flex overflow-hidden px-4 @3xl:px-8",
        str(props, "height") === "large" ? "min-h-[28rem] @3xl:min-h-[34rem]" : "min-h-[20rem] @3xl:min-h-[24rem]",
        image ? "text-white" : "bg-gradient-to-br from-primary to-primary/70 text-primary-foreground",
      )}
    >
      {image && (
        <>
          <Image src={image} alt="" fill unoptimized priority={index === 0} className="-z-20 object-cover" />
          <div className="absolute inset-0 -z-10 bg-black" style={{ opacity: num(props, "overlay", 35) / 100 }} />
        </>
      )}
      <div className={cn("mx-auto flex w-full max-w-6xl flex-col justify-center gap-5 py-14", center && "items-center text-center")}>
        <Heading className="max-w-3xl text-4xl font-bold tracking-tight text-balance @3xl:text-6xl">{str(props, "heading")}</Heading>
        {str(props, "subheading") && <p className="max-w-2xl text-lg opacity-90 @3xl:text-xl">{str(props, "subheading")}</p>}
        {(primaryLabel || secondaryLabel) && (
          <div className="flex flex-wrap gap-3">
            {primaryLabel && (
              <Button asChild size="lg" variant="accent">
                <Link href={siteHref(context.base, str(props, "primaryLink"))}>{primaryLabel}</Link>
              </Button>
            )}
            {secondaryLabel && (
              <Button asChild size="lg" variant="outline" className="border-current bg-transparent text-inherit hover:bg-white/10">
                <Link href={siteHref(context.base, str(props, "secondaryLink"))}>{secondaryLabel}</Link>
              </Button>
            )}
          </div>
        )}
      </div>
    </section>
  );
}

export function CtaBlock({ block, context }: BlockRenderProps) {
  const { props } = block;
  const style = str(props, "style", "primary");
  const label = str(props, "buttonLabel");
  return (
    <section className="px-4 py-10 @3xl:px-8">
      <div
        className={cn(
          "mx-auto flex max-w-6xl flex-col items-start gap-4 rounded-xl p-8 @3xl:flex-row @3xl:items-center @3xl:justify-between @3xl:p-10",
          style === "accent" && "bg-accent text-accent-foreground",
          style === "dark" && "bg-foreground text-background",
          style === "primary" && "bg-primary text-primary-foreground",
        )}
      >
        <div className="flex flex-col gap-1">
          <h2 className="text-2xl font-bold tracking-tight">{str(props, "heading")}</h2>
          {str(props, "text") && <p className="opacity-90">{str(props, "text")}</p>}
        </div>
        {label && (
          <Button asChild size="lg" variant={style === "primary" ? "accent" : "default"} className="shrink-0">
            <Link href={siteHref(context.base, str(props, "buttonLink"))}>{label}</Link>
          </Button>
        )}
      </div>
    </section>
  );
}

export function StatsBlock({ block }: BlockRenderProps) {
  const entries = items(block.props, "items");
  return (
    <Section heading={str(block.props, "heading")} align="center">
      <dl className="grid grid-cols-2 gap-4 @3xl:grid-cols-[repeat(auto-fit,minmax(10rem,1fr))]">
        {entries.map((entry, i) => (
          <div key={i} className="flex flex-col items-center gap-1 rounded-xl border bg-card p-6 text-center">
            <dd className="text-3xl font-bold text-primary">{str(entry, "value")}</dd>
            <dt className="text-sm text-muted-foreground">{str(entry, "label")}</dt>
          </div>
        ))}
      </dl>
    </Section>
  );
}
