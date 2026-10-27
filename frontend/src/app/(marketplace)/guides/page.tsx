import { BookOpenIcon } from "lucide-react";
import type { Metadata } from "next";
import Link from "next/link";
import { Suspense } from "react";
import { GuideCard } from "@/components/guides/guide-card";
import { Button } from "@/components/ui/button";
import { Chip, ChipGroup } from "@/components/ui/chip";
import { Container } from "@/components/ui/container";
import { EmptyState } from "@/components/ui/empty-state";
import { PageHeader } from "@/components/ui/headings";
import { Skeleton } from "@/components/ui/skeleton";
import { getGuides } from "@/lib/guides/server";
import { categoryFromSlug, GUIDE_CATEGORIES } from "@/lib/guides/types";
import { first } from "@/lib/listings/filters";

export const metadata: Metadata = {
  title: "Reviews & guides",
  description: "Vehicle reviews, buying guides, maintenance checklists and safety advice from the MarketWave team.",
  alternates: { canonical: "/guides" },
};

const PAGE_SIZE = 12;

export default function GuidesPage(props: PageProps<"/guides">) {
  return (
    <>
      <PageHeader eyebrow="Reviews & guides" title="Read before you buy"
        description="Reviews, buying guides, maintenance checklists and safety advice, written by the MarketWave team." />
      <Container className="flex flex-col gap-10 pt-8 pb-16 sm:pt-10 sm:pb-24">
        <Suspense fallback={<GuidesSkeleton />}>
          <Guides searchParams={props.searchParams} />
        </Suspense>
      </Container>
    </>
  );
}

const href = (category: string | undefined, page = 1) => {
  const params = new URLSearchParams();
  if (category) params.set("category", category);
  if (page > 1) params.set("page", String(page));
  return params.size ? `/guides?${params}` : "/guides";
};

async function Guides({ searchParams }: Pick<PageProps<"/guides">, "searchParams">) {
  const params = await searchParams;
  const category = categoryFromSlug(first(params, "category"));
  const page = Math.max(1, Number.parseInt(first(params, "page") ?? "1", 10) || 1);
  const result = await getGuides(category?.value, page - 1, PAGE_SIZE);
  // The newest featured article leads the first page of everything.
  const featured = page === 1 && !category ? result.items.find((guide) => guide.featured) : undefined;
  const rest = result.items.filter((guide) => guide !== featured);

  return (
    <>
      <ChipGroup label="Categories">
        <Chip variant="choice" asChild>
          <Link href="/guides" aria-current={!category ? "page" : undefined}>All</Link>
        </Chip>
        {GUIDE_CATEGORIES.map((option) => (
          <Chip key={option.slug} variant="choice" asChild>
            <Link href={href(option.slug)} aria-current={category?.slug === option.slug ? "page" : undefined}>{option.label}</Link>
          </Chip>
        ))}
      </ChipGroup>

      {featured && <GuideCard guide={featured} large className="lg:grid lg:grid-cols-[1.4fr_1fr] lg:items-center lg:gap-10" />}

      {result.items.length === 0 ? (
        <EmptyState icon={<BookOpenIcon />} title={category ? `No ${category.label.toLowerCase()} yet` : "No articles yet"}
          action={category ? <Button variant="outline" asChild><Link href="/guides">See all articles</Link></Button> : undefined}>
          New reviews and guides are added every month.
        </EmptyState>
      ) : (
        <ul className="grid gap-x-6 gap-y-12 sm:grid-cols-2 lg:grid-cols-3">
          {rest.map((guide) => <li key={guide.slug}><GuideCard guide={guide} /></li>)}
        </ul>
      )}

      {result.totalPages > 1 && (
        <nav aria-label="Pages" className="flex items-center justify-between gap-4 border-t pt-6 text-sm">
          {page > 1 ? <Button variant="outline" asChild><Link href={href(category?.slug, page - 1)}>Newer articles</Link></Button> : <span />}
          <span className="font-mono text-xs text-muted-foreground tabular-nums">Page {page} of {result.totalPages}</span>
          {page < result.totalPages ? <Button variant="outline" asChild><Link href={href(category?.slug, page + 1)}>Older articles</Link></Button> : <span />}
        </nav>
      )}
    </>
  );
}

function GuidesSkeleton() {
  return (
    <div className="flex flex-col gap-10" aria-busy>
      <Skeleton className="h-8 w-96 max-w-full" />
      <div className="grid gap-6 sm:grid-cols-2 lg:grid-cols-3">
        {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="aspect-[3/2] w-full" />)}
      </div>
    </div>
  );
}
