import type { Metadata } from "next";
import { Suspense } from "react";
import { AdResults } from "@/components/listings/ad-results";
import { SortSelect } from "@/components/listings/sort-select";
import { VehicleFilters } from "@/components/listings/vehicle-filters";
import { Container } from "@/components/ui/container";
import { Skeleton } from "@/components/ui/skeleton";
import { brandIdOf, resultsTitle, toApiFilters } from "@/lib/listings/filters";
import { getModels, getTaxonomy, searchAds } from "@/lib/listings/server";

export async function generateMetadata({ searchParams }: PageProps<"/vehicles">): Promise<Metadata> {
  const params = await searchParams;
  const taxonomy = await getTaxonomy().catch(() => null);
  if (!taxonomy) return { title: "Vehicles for sale" };
  const brandId = brandIdOf(params, taxonomy);
  const title = resultsTitle(params, taxonomy, brandId ? await getModels(brandId) : []);
  return { title, description: `${title} on MarketWave: compare prices, mileage and photos from sellers and dealers.` };
}

export default function VehiclesPage(props: PageProps<"/vehicles">) {
  return (
    <Container className="py-6 sm:py-10">
      <Suspense fallback={<ResultsSkeleton />}>
        <Vehicles searchParams={props.searchParams} />
      </Suspense>
    </Container>
  );
}

async function Vehicles({ searchParams }: Pick<PageProps<"/vehicles">, "searchParams">) {
  const params = await searchParams;
  const taxonomy = await getTaxonomy();
  const brandId = brandIdOf(params, taxonomy);
  const models = brandId ? await getModels(brandId) : [];
  const filters = toApiFilters(params, taxonomy, models);
  const page = await searchAds(filters);

  return (
    <div className="grid gap-6 lg:grid-cols-[260px_minmax(0,1fr)] lg:gap-10">
      <VehicleFilters taxonomy={taxonomy} />
      <div className="flex min-w-0 flex-col gap-5">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">{resultsTitle(params, taxonomy, models)}</h1>
          <SortSelect />
        </div>
        <AdResults key={JSON.stringify(filters)} initial={page} filters={filters} />
      </div>
    </div>
  );
}

function ResultsSkeleton() {
  return (
    <div className="grid gap-10 lg:grid-cols-[260px_minmax(0,1fr)]" aria-busy>
      <div className="hidden flex-col gap-4 lg:flex">
        {Array.from({ length: 8 }, (_, i) => <Skeleton key={i} className="h-14 w-full" />)}
      </div>
      <div className="flex flex-col gap-5">
        <Skeleton className="h-9 w-64" />
        <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-3">
          {Array.from({ length: 6 }, (_, i) => <Skeleton key={i} className="aspect-[4/5] w-full rounded-xl" />)}
        </div>
      </div>
    </div>
  );
}
