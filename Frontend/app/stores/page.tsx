'use client';

import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { Search, Store, MapPin, ChevronRight } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { storeApi } from '@/lib/api/stores';

export default function StoresPage() {
  const [q, setQ] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['stores', q],
    queryFn: () => storeApi.search({ q: q || undefined }),
    staleTime: 30_000,
  });

  const stores = data?.content ?? [];

  return (
    <div className="container py-12">
      <div className="max-w-4xl mx-auto">
        <div className="text-center mb-10">
          <h1 className="heading-section mb-3">Verified Dealers</h1>
          <p className="text-[#6b7280] text-sm">Browse certified dealerships and private sellers on MarketWave.</p>
        </div>

        <div className="mb-8">
          <Input
            placeholder="Search stores..."
            value={q}
            onChange={(e) => setQ(e.target.value)}
            icon={<Search className="w-4 h-4" />}
          />
        </div>

        {isLoading ? (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
            {Array.from({ length: 6 }).map((_, i) => (
              <div key={i} className="glass-card overflow-hidden">
                <Skeleton className="w-full h-28" />
                <div className="p-4 space-y-2">
                  <Skeleton className="h-4 w-2/3" />
                  <Skeleton className="h-3 w-1/2" />
                </div>
              </div>
            ))}
          </div>
        ) : stores.length === 0 ? (
          <EmptyState
            icon={<Store className="w-7 h-7 text-[#1a56db]/60" />}
            title="No stores found"
            description={q ? `No stores match "${q}".` : 'No verified dealers are listed yet.'}
          />
        ) : (
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
            {stores.map((store) => {
              const logo = store.media?.find((m) => m.mediaType === 'LOGO')?.url;
              const banner = store.media?.find((m) => m.mediaType === 'BANNER')?.url;
              return (
                <Link key={store.id} href={`/stores/${store.slug}`}>
                  <div className="glass-card overflow-hidden group hover:shadow-lg transition-all duration-200 cursor-pointer">
                    <div className="h-28 bg-gradient-to-br from-[#1a56db]/10 to-[#e8f0fe] relative overflow-hidden">
                      {banner ? (
                        <img src={banner} alt="" className="w-full h-full object-cover group-hover:scale-105 transition-transform duration-300" />
                      ) : (
                        <div className="absolute inset-0 flex items-center justify-center">
                          <Store className="w-10 h-10 text-[#1a56db]/20" />
                        </div>
                      )}
                      {logo && (
                        <div className="absolute bottom-3 left-3 w-10 h-10 rounded-[8px] bg-white shadow-sm overflow-hidden border border-white">
                          <img src={logo} alt={store.name} className="w-full h-full object-contain p-1" />
                        </div>
                      )}
                    </div>

                    <div className="p-4">
                      <div className="flex items-start justify-between gap-2 mb-1">
                        <h3 className="text-sm font-semibold text-[#0f172a] group-hover:text-[#1a56db] transition-colors leading-tight">
                          {store.name}
                        </h3>
                        <ChevronRight className="w-4 h-4 text-[#9ca3af] shrink-0 group-hover:text-[#1a56db] transition-colors mt-0.5" />
                      </div>
                      {(store.city || store.country) && (
                        <div className="flex items-center gap-1 text-xs text-[#9ca3af] mb-2">
                          <MapPin className="w-3 h-3" />
                          {[store.city, store.country].filter(Boolean).join(', ')}
                        </div>
                      )}
                      {store.description && (
                        <p className="text-xs text-[#6b7280] line-clamp-2">{store.description}</p>
                      )}
                    </div>
                  </div>
                </Link>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
}
