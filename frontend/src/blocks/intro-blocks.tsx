import Image from "next/image";
import Link from "next/link";
import { Button } from "@/components/ui/button";
import { cn } from "@/lib/utils";
import { Eyebrow, Section } from "./section";
import { items, num, siteHref, str, type BlockRenderProps } from "./types";

/**
 * The opening banner. What's behind the text, in order: the block's own photo, the store's
 * cover photo (background "cover"), a dark band with one glow ("night", also the cover's
 * fallback), or the dealer's colours ("brand", and documents from before the choice).
 */
export function HeroBlock({ block, context, index }: BlockRenderProps) {
  const { props } = block;
  const background = str(props, "background", "brand");
  const photo = str(props, "image") || (background === "cover" ? context.store.coverUrl ?? "" : "");
  const dark = Boolean(photo) || background === "night" || background === "cover";
  const center = str(props, "align") === "center";
  const Heading = index === 0 ? "h1" : "h2";
  const eyebrow = str(props, "eyebrow");
  const primaryLabel = str(props, "primaryLabel");
  const secondaryLabel = str(props, "secondaryLabel");

  return (
    <section
      className={cn(
        "relative isolate flex overflow-hidden px-4 @3xl:px-8",
        str(props, "height") === "large" ? "min-h-[30rem] @3xl:min-h-[38rem]" : "min-h-[22rem] @3xl:min-h-[26rem]",
        dark ? "night" : "bg-gradient-to-br from-primary to-primary/70 text-primary-foreground",
        !photo && dark && "glow-brand [--glow-x:85%] [--glow-y:20%]",
      )}
    >
      {photo && (
        <>
          <Image src={photo} alt="" fill unoptimized preload={index === 0} sizes="100vw" className="-z-20 object-cover" />
          {/* Readable on any photo: a scrim behind the text, and the dealer's chosen darkening on top. */}
          <div className={cn("absolute inset-0 -z-10", center
            ? "bg-[linear-gradient(0deg,rgb(6_6_7/0.75),rgb(6_6_7/0.25))]"
            : "bg-[linear-gradient(90deg,rgb(6_6_7/0.85),rgb(6_6_7/0.35)_60%,rgb(6_6_7/0.1))]")} />
          <div className="absolute inset-0 -z-10 bg-night" style={{ opacity: num(props, "overlay", 20) / 100 }} />
        </>
      )}
      <div className={cn("mx-auto flex w-full max-w-6xl flex-col justify-center gap-5 py-16", center && "items-center text-center")}>
        {eyebrow && <Eyebrow className={cn(!dark && "text-current! opacity-85")}>{eyebrow}</Eyebrow>}
        <Heading className="max-w-3xl text-[2.5rem] leading-[1.02] font-bold tracking-[-0.045em] text-balance @3xl:text-[4rem]">
          {str(props, "heading")}
        </Heading>
        {str(props, "subheading") && (
          <p className={cn("max-w-2xl text-lg text-pretty @3xl:text-xl", dark ? "text-night-subtle" : "opacity-90")}>{str(props, "subheading")}</p>
        )}
        {(primaryLabel || secondaryLabel) && (
          <div className="mt-2 flex flex-wrap gap-3">
            {primaryLabel && (
              <Button asChild size="lg" variant={dark ? "default" : "accent"}>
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

/** A full-width band with one thing to do: in the dealer's main colour, accent, or dark. */
export function CtaBlock({ block, context }: BlockRenderProps) {
  const { props } = block;
  const style = str(props, "style", "primary");
  const label = str(props, "buttonLabel");
  return (
    <section
      className={cn(
        "px-4 py-14 @3xl:px-8 @3xl:py-20",
        style === "accent" && "bg-accent text-accent-foreground",
        style === "dark" && "night hairline-brand glow-brand [--glow-x:90%] [--glow-y:50%]",
        style === "primary" && "bg-primary text-primary-foreground",
      )}
    >
      <div className="mx-auto flex max-w-6xl flex-col items-start gap-6 @3xl:flex-row @3xl:items-center @3xl:justify-between">
        <div className="flex max-w-2xl flex-col gap-2">
          <h2 className="text-3xl leading-[1.05] font-bold tracking-[-0.035em] text-balance @3xl:text-[2.5rem]">{str(props, "heading")}</h2>
          {str(props, "text") && <p className={cn("text-lg", style === "dark" ? "text-night-subtle" : "opacity-90")}>{str(props, "text")}</p>}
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

/** Ruled numbers: big figures in mono, with what they count underneath. */
export function StatsBlock({ block }: BlockRenderProps) {
  const entries = items(block.props, "items");
  return (
    <Section eyebrow={str(block.props, "eyebrow")} heading={str(block.props, "heading")}>
      <dl className="grid grid-cols-2 border-t @3xl:grid-cols-[repeat(auto-fit,minmax(10rem,1fr))]">
        {entries.map((entry, i) => (
          <div key={i} className="flex flex-col-reverse gap-2 border-b py-6 pr-4 @3xl:border-b-0 @3xl:border-l @3xl:py-8 @3xl:pl-6 @3xl:first:border-l-0 @3xl:first:pl-0">
            <dt className="text-sm text-muted-foreground">{str(entry, "label")}</dt>
            <dd className="font-mono text-3xl font-semibold tracking-[-0.04em] tabular-nums @3xl:text-[2.75rem]">{str(entry, "value")}</dd>
          </div>
        ))}
      </dl>
    </Section>
  );
}
