import { ArrowRightIcon } from "lucide-react";
import type { Metadata } from "next";
import Image from "next/image";
import Link from "next/link";
import { notFound } from "next/navigation";
import { Suspense } from "react";
import { GuideBody } from "@/components/guides/guide-body";
import { formatGuideDate, GuideCard } from "@/components/guides/guide-card";
import { AdCard } from "@/components/listings/ad-card";
import { BackLink } from "@/components/ui/back-link";
import { Container } from "@/components/ui/container";
import { SectionHeading } from "@/components/ui/headings";
import { Skeleton } from "@/components/ui/skeleton";
import { getGuide, getGuides } from "@/lib/guides/server";
import { categoryLabel, GUIDE_CATEGORIES, type GuideView } from "@/lib/guides/types";
import { toAdCard } from "@/lib/search/params";
import { searchAds } from "@/lib/search/server";

export async function generateMetadata({ params }: PageProps<"/guides/[slug]">): Promise<Metadata> {
  const { slug } = await params;
  const guide = await getGuide(slug);
  if (!guide) return { title: "Article not found", robots: { index: false } };
  return {
    title: guide.title,
    description: guide.excerpt ?? undefined,
    alternates: { canonical: `/guides/${guide.slug}` },
    openGraph: {
      type: "article",
      title: guide.title,
      description: guide.excerpt ?? undefined,
      publishedTime: guide.publishedAt,
      images: guide.coverUrl ? [{ url: guide.coverUrl }] : undefined,
    },
    twitter: { card: guide.coverUrl ? "summary_large_image" : "summary" },
  };
}

/** One Reviews & guides article, then the vehicles it is about (live) and more articles. */
export default function GuidePage(props: PageProps<"/guides/[slug]">) {
  return (
    <Suspense fallback={<GuideSkeleton />}>
      <Guide params={props.params} />
    </Suspense>
  );
}

async function Guide({ params }: Pick<PageProps<"/guides/[slug]">, "params">) {
  const { slug } = await params;
  const guide = await getGuide(slug);
  if (!guide) notFound();
  const category = GUIDE_CATEGORIES.find((option) => option.value === guide.category);

  return (
    <>
      <article>
        <header className="border-b bg-subtle">
          <Container className="flex max-w-4xl flex-col gap-5 pt-8 pb-10 sm:pt-12 sm:pb-14">
            <BackLink href="/guides">All articles</BackLink>
            <p className="eyebrow">
              {category ? <Link href={`/guides?category=${category.slug}`} className="hover:underline">{category.label}</Link> : categoryLabel(guide.category)}
            </p>
            <h1 className="title">{guide.title}</h1>
            {guide.excerpt && <p className="max-w-2xl text-lg text-muted-foreground text-pretty">{guide.excerpt}</p>}
            <p className="font-mono text-xs text-muted-foreground tabular-nums">
              {guide.byline} <span aria-hidden>·</span> {guide.readingMinutes} min read <span aria-hidden>·</span>{" "}
              <time dateTime={guide.publishedAt}>{formatGuideDate(guide.publishedAt)}</time>
            </p>
          </Container>
        </header>

        {guide.coverUrl && (
          <Container className="max-w-5xl pt-8 sm:pt-12">
            <div className="relative aspect-[16/9] overflow-hidden rounded-xl bg-subtle">
              <Image src={guide.coverUrl} alt="" fill preload unoptimized sizes="(min-width: 1024px) 1024px, 100vw" className="object-cover" />
            </div>
          </Container>
        )}

        <Container className="max-w-3xl pt-10 pb-16 sm:pt-14">
          <GuideBody text={guide.body} />
        </Container>
        <script type="application/ld+json" dangerouslySetInnerHTML={{ __html: JSON.stringify(articleData(guide)).replace(/</g, "\\u003c") }} />
      </article>

      <Suspense fallback={null}>
        <Vehicles guide={guide} />
      </Suspense>
      <Suspense fallback={null}>
        <MoreGuides slug={guide.slug} />
      </Suspense>
    </>
  );
}

function articleData(guide: GuideView) {
  return {
    "@context": "https://schema.org",
    "@type": guide.category === "REVIEW" ? "Review" : "Article",
    headline: guide.title,
    description: guide.excerpt ?? undefined,
    image: guide.coverUrl ?? undefined,
    datePublished: guide.publishedAt,
    dateModified: guide.updatedAt,
    author: { "@type": "Organization", name: guide.byline },
    publisher: { "@type": "Organization", name: "MarketWave" },
  };
}

/** Live ads of the make (and model) the article is about. */
async function Vehicles({ guide }: { guide: GuideView }) {
  if (!guide.brandSlug) return null;
  const filters: Record<string, string> = guide.modelSlug ? { brand: guide.brandSlug, model: guide.modelSlug } : { brand: guide.brandSlug };
  const { items } = await searchAds(filters, 4);
  if (items.length === 0) return null;
  const all = `/vehicles?${new URLSearchParams(filters)}`;
  return (
    <section aria-labelledby="vehicles-title" className="border-t bg-subtle py-16 sm:py-20">
      <Container>
        <SectionHeading id="vehicles-title" eyebrow="For sale now" title="Vehicles in this guide" compact
          aside={<Link href={all} className="inline-flex items-center gap-2 border-b border-current pb-0.5 text-sm font-semibold text-foreground">See them all <ArrowRightIcon className="size-4" /></Link>} />
        <ul className="grid gap-4 sm:grid-cols-2 lg:grid-cols-4">
          {items.map((hit) => <li key={hit.id}><AdCard ad={toAdCard(hit)} className="h-full" /></li>)}
        </ul>
      </Container>
    </section>
  );
}

async function MoreGuides({ slug }: { slug: string }) {
  const { items } = await getGuides(undefined, 0, 4);
  const more = items.filter((guide) => guide.slug !== slug).slice(0, 3);
  if (more.length === 0) return null;
  return (
    <section aria-labelledby="more-title" className="border-t py-16 sm:py-20">
      <Container>
        <SectionHeading id="more-title" eyebrow="Keep reading" title="More reviews & guides" compact />
        <ul className="grid gap-x-6 gap-y-10 md:grid-cols-3">
          {more.map((guide) => <li key={guide.slug}><GuideCard guide={guide} /></li>)}
        </ul>
      </Container>
    </section>
  );
}

function GuideSkeleton() {
  return (
    <div aria-busy>
      <div className="border-b bg-subtle">
        <Container className="flex max-w-4xl flex-col gap-4 pt-12 pb-14">
          <Skeleton className="h-4 w-24" />
          <Skeleton className="h-12 w-full" />
          <Skeleton className="h-5 w-2/3" />
        </Container>
      </div>
      <Container className="max-w-5xl pt-12">
        <Skeleton className="aspect-[16/9] w-full" />
      </Container>
    </div>
  );
}
