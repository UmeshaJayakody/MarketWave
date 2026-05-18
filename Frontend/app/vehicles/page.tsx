'use client';

import { useState, useCallback } from 'react'; import { Suspense } from 'react';
import { useSearchParams, useRouter } from 'next/navigation';
import { useQuery } from '@tanstack/react-query';
import { SlidersHorizontal, Search, LayoutGrid, List, X, PlusCircle } from 'lucide-react';
import Link from 'next/link';
import { VehicleCard } from '@/components/vehicle/vehicle-card';
import { Button } from '@/components/ui/button';
import { Input } from '@/components/ui/input';
import { Select } from '@/components/ui/select';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { CardSkeleton } from '@/components/ui/loading';
import { vehicleApi } from '@/lib/api/vehicles';
import type { SearchFilters } from '@/lib/types';
import { cn } from '@/lib/utils/cn';

const FUEL_TYPES = ['PETROL', 'DIESEL', 'ELECTRIC', 'HYBRID', 'LPG'];
const TRANSMISSIONS = ['AUTOMATIC', 'MANUAL', 'CVT'];
const CONDITIONS = ['NEW', 'USED', 'CERTIFIED_PRE_OWNED'];

function VehiclesList() {
  const router = useRouter();
  const searchParams = useSearchParams();
  const [filtersOpen, setFiltersOpen] = useState(false);
  const [viewMode, setViewMode] = useState<'grid' | 'list'>('grid');

  const [filters, setFilters] = useState<SearchFilters>({
    q: searchParams.get('q') ?? undefined,
    country: searchParams.get('country') ?? undefined,
    categoryId: searchParams.get('categoryId') ? Number(searchParams.get('categoryId')) : undefined,
    sort: (searchParams.get('sort') as SearchFilters['sort']) ?? 'latest',
    page: 1,
    size: 12,
  });

  const { data: brands } = useQuery({ queryKey: ['brands'], queryFn: vehicleApi.getBrands, staleTime: Infinity });
  const { data: categories } = useQuery({ queryKey: ['categories'], queryFn: vehicleApi.getCategories, staleTime: Infinity });
  const { data: modelsData } = useQuery({
    queryKey: ['models', filters.brandId],
    queryFn: () => vehicleApi.getModels(filters.brandId!),
    enabled: !!filters.brandId,
    staleTime: Infinity,
  });

  const { data, isLoading, isFetching } = useQuery({
    queryKey: ['ads', 'search', filters],
    queryFn: () => vehicleApi.search(filters),
    staleTime: 30_000,
    placeholderData: (prev) => prev,
  });

  function updateFilter(key: keyof SearchFilters, value: unknown) {
    setFilters((f) => ({ ...f, [key]: value || undefined, page: 1 }));
  }

  function clearFilters() {
    setFilters({ sort: 'latest', page: 1, size: 12 });
  }

  const totalItems = data?.totalElements ?? 0;
  const totalPages = data?.totalPages ?? 1;
  const vehicles = data?.content ?? [];

  const hasActiveFilters = !!(
    filters.q || filters.country || filters.brandId || filters.modelId ||
    filters.categoryId || filters.priceMin || filters.priceMax ||
    filters.yearMin || filters.yearMax || filters.fuelType ||
    filters.transmission || filters.condition
  );

  return (
    <div className="container py-8">
      {/* Header */}
      <div className="flex flex-col sm:flex-row sm:items-center justify-between gap-4 mb-6">
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">Browse Vehicles</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">
            {isLoading ? 'Loading...' : `${totalItems.toLocaleString()} listings found`}
          </p>
        </div>
        <div className="flex items-center gap-2">
          <button
            onClick={() => setViewMode('grid')}
            className={cn('p-2 rounded-[8px] transition-colors', viewMode === 'grid' ? 'bg-[#e8f0fe] text-[#1a56db]' : 'text-[#6b7280] hover:bg-black/[0.04]')}
          >
            <LayoutGrid className="w-4 h-4" />
          </button>
          <button
            onClick={() => setViewMode('list')}
            className={cn('p-2 rounded-[8px] transition-colors', viewMode === 'list' ? 'bg-[#e8f0fe] text-[#1a56db]' : 'text-[#6b7280] hover:bg-black/[0.04]')}
          >
            <List className="w-4 h-4" />
          </button>
          <Link href="/seller/ads/create">
            <Button size="sm">
              <PlusCircle className="w-4 h-4" />
              Post Ad
            </Button>
          </Link>
        </div>
      </div>

      {/* Search + sort bar */}
      <div className="glass-card p-3 flex flex-col sm:flex-row gap-2 mb-5">
        <div className="flex-1">
          <Input
            placeholder="Search brand, model, title..."
            value={filters.q ?? ''}
            onChange={(e) => updateFilter('q', e.target.value)}
            icon={<Search className="w-4 h-4" />}
          />
        </div>
        <Select
          value={filters.country ?? ''}
          onChange={(e) => updateFilter('country', e.target.value)}
          className="sm:w-40"
        >
          <option value="">All Countries</option>
          <option value="LK">Sri Lanka</option>
          <option value="MV">Maldives</option>
          <option value="SG">Singapore</option>
          <option value="AU">Australia</option>
        </Select>
        <Select
          value={filters.sort ?? 'latest'}
          onChange={(e) => updateFilter('sort', e.target.value as SearchFilters['sort'])}
          className="sm:w-40"
        >
          <option value="latest">Latest first</option>
          <option value="price_asc">Price: Low to High</option>
          <option value="price_desc">Price: High to Low</option>
          <option value="most_viewed">Most Viewed</option>
        </Select>
        <button
          onClick={() => setFiltersOpen(!filtersOpen)}
          className={cn(
            'flex items-center gap-2 px-3 h-10 rounded-[10px] text-sm font-medium border transition-colors',
            filtersOpen || hasActiveFilters
              ? 'bg-[#e8f0fe] text-[#1a56db] border-[#1a56db]/20'
              : 'bg-white/70 text-[#374151] border-black/[0.10] hover:bg-white'
          )}
        >
          <SlidersHorizontal className="w-4 h-4" />
          Filters
          {hasActiveFilters && <span className="w-2 h-2 bg-[#1a56db] rounded-full" />}
        </button>
      </div>

      {/* Expanded filters */}
      {filtersOpen && (
        <div className="glass-card p-5 mb-5">
          <div className="flex items-center justify-between mb-4">
            <h3 className="text-sm font-semibold text-[#0f172a]">Filters</h3>
            {hasActiveFilters && (
              <button onClick={clearFilters} className="flex items-center gap-1 text-xs text-[#dc2626] hover:underline">
                <X className="w-3.5 h-3.5" />
                Clear all
              </button>
            )}
          </div>
          <div className="grid grid-cols-2 md:grid-cols-4 gap-3">
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Category</p>
              <Select value={String(filters.categoryId ?? '')} onChange={(e) => updateFilter('categoryId', Number(e.target.value) || undefined)}>
                <option value="">All</option>
                {categories?.map((c) => <option key={c.id} value={c.id}>{c.name}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Brand</p>
              <Select value={String(filters.brandId ?? '')} onChange={(e) => updateFilter('brandId', Number(e.target.value) || undefined)}>
                <option value="">All brands</option>
                {brands?.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Model</p>
              <Select value={String(filters.modelId ?? '')} onChange={(e) => updateFilter('modelId', Number(e.target.value) || undefined)} disabled={!filters.brandId}>
                <option value="">All models</option>
                {modelsData?.map((m) => <option key={m.id} value={m.id}>{m.name}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Condition</p>
              <Select value={filters.condition ?? ''} onChange={(e) => updateFilter('condition', e.target.value)}>
                <option value="">Any</option>
                {CONDITIONS.map((c) => <option key={c} value={c}>{c.replace('_', ' ')}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Fuel Type</p>
              <Select value={filters.fuelType ?? ''} onChange={(e) => updateFilter('fuelType', e.target.value)}>
                <option value="">Any</option>
                {FUEL_TYPES.map((f) => <option key={f} value={f}>{f}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Transmission</p>
              <Select value={filters.transmission ?? ''} onChange={(e) => updateFilter('transmission', e.target.value)}>
                <option value="">Any</option>
                {TRANSMISSIONS.map((t) => <option key={t} value={t}>{t}</option>)}
              </Select>
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Year from</p>
              <Input type="number" placeholder="e.g. 2018" value={filters.yearMin ?? ''} onChange={(e) => updateFilter('yearMin', Number(e.target.value) || undefined)} />
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Year to</p>
              <Input type="number" placeholder="e.g. 2024" value={filters.yearMax ?? ''} onChange={(e) => updateFilter('yearMax', Number(e.target.value) || undefined)} />
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Min price</p>
              <Input type="number" placeholder="0" value={filters.priceMin ?? ''} onChange={(e) => updateFilter('priceMin', Number(e.target.value) || undefined)} />
            </div>
            <div>
              <p className="text-xs font-medium text-[#6b7280] mb-1.5">Max price</p>
              <Input type="number" placeholder="Any" value={filters.priceMax ?? ''} onChange={(e) => updateFilter('priceMax', Number(e.target.value) || undefined)} />
            </div>
          </div>
        </div>
      )}

      {/* Results */}
      <div className={cn(
        'grid gap-5',
        viewMode === 'grid' ? 'grid-cols-1 sm:grid-cols-2 lg:grid-cols-3' : 'grid-cols-1'
      )}>
        {(isLoading || isFetching) && vehicles.length === 0
          ? Array.from({ length: 9 }).map((_, i) => <CardSkeleton key={i} />)
          : vehicles.map((v) => (
              <VehicleCard key={v.id} vehicle={v} className={viewMode === 'list' ? 'flex gap-4' : ''} />
            ))}
      </div>

      {!isLoading && vehicles.length === 0 && (
        <EmptyState
          title="No vehicles found"
          description="Try adjusting your search or filters to find what you're looking for."
          action={
            <Link href="/seller/ads/create">
              <Button>Post Your Vehicle</Button>
            </Link>
          }
        />
      )}

      {/* Pagination */}
      {totalPages > 1 && (
        <div className="flex justify-center mt-8">
          <Pagination
            page={filters.page ?? 1}
            totalPages={totalPages}
            onPageChange={(p) => setFilters((f) => ({ ...f, page: p }))}
          />
        </div>
      )}
    </div>
  );
}

export default function VehiclesPage() {
  return (
    <Suspense>
      <VehiclesList />
    </Suspense>
  );
}
