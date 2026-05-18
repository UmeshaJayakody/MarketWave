'use client';

import { use } from 'react';
import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { ArrowLeft, Store, MapPin, Globe, Phone, MessageSquare } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { VehicleCard } from '@/components/vehicle/vehicle-card';
import { storeApi } from '@/lib/api/stores';
import { useAuthStore } from '@/lib/store/auth-store';
import { chatApi } from '@/lib/api/chat';
import { useRouter } from 'next/navigation';
import { toast } from 'sonner';

export default function StoreStorefrontPage({ params }: { params: Promise<{ id: string }> }) {
  const { id: slug } = use(params);
  const router = useRouter();
  const { isAuthenticated } = useAuthStore();

  const { data: store, isLoading } = useQuery({
    queryKey: ['store', slug],
    queryFn: () => storeApi.getBySlug(slug),
  });

  const { data: adsData, isLoading: adsLoading } = useQuery({
    queryKey: ['store-ads', slug],
    queryFn: () => storeApi.getAds(store!.id),
    enabled: !!store?.id,
  });

  const ads = adsData?.content ?? [];

  const banner = store?.media?.find((m) => m.mediaType === 'BANNER')?.url;
  const logo = store?.media?.find((m) => m.mediaType === 'LOGO')?.url;

  async function handleContact() {
    if (!isAuthenticated) { router.push('/login'); return; }
    if (!store?.ownerId) { toast.error('Contact not available'); return; }
    try {
      const conv = await chatApi.getOrCreateConversation(store.ownerId);
      router.push(`/my/chats/${conv.id}`);
    } catch {
      toast.error('Failed to open conversation');
    }
  }

  if (isLoading) {
    return (
      <div className="container py-8 max-w-5xl mx-auto">
        <Skeleton className="h-56 w-full rounded-[18px] mb-6" />
        <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
          <div className="lg:col-span-2 space-y-4">
            {Array.from({ length: 4 }).map((_, i) => <Skeleton key={i} className="h-48 rounded-[14px]" />)}
          </div>
          <Skeleton className="h-64 rounded-[14px]" />
        </div>
      </div>
    );
  }

  if (!store) {
    return (
      <div className="container py-16 text-center">
        <p className="text-sm text-[#6b7280]">Store not found.</p>
        <Link href="/stores"><Button className="mt-4" variant="outline">Back to Stores</Button></Link>
      </div>
    );
  }

  return (
    <div className="container py-8 max-w-5xl mx-auto">
      <Link href="/stores" className="inline-flex items-center gap-1.5 text-sm text-[#6b7280] hover:text-[#0f172a] mb-5">
        <ArrowLeft className="w-4 h-4" />
        All Stores
      </Link>

      {/* Hero banner */}
      <div className="relative h-52 rounded-[18px] overflow-hidden mb-6 bg-gradient-to-br from-[#1a56db]/10 to-[#e8f0fe]">
        {banner && <img src={banner} alt="" className="w-full h-full object-cover" />}
        <div className="absolute inset-0 bg-gradient-to-t from-black/30 to-transparent" />
        {logo && (
          <div className="absolute bottom-4 left-5 w-14 h-14 rounded-[10px] bg-white shadow-lg overflow-hidden border-2 border-white">
            <img src={logo} alt={store.name} className="w-full h-full object-contain p-1.5" />
          </div>
        )}
        <div className="absolute bottom-4 left-24 right-4 flex items-end justify-between">
          <div>
            <h1 className="text-xl font-bold text-white drop-shadow">{store.name}</h1>
            {(store.city || store.country) && (
              <div className="flex items-center gap-1 text-white/80 text-xs mt-0.5">
                <MapPin className="w-3 h-3" />
                {[store.city, store.country].filter(Boolean).join(', ')}
              </div>
            )}
          </div>
          <StatusBadge status={store.status} />
        </div>
      </div>

      <div className="grid grid-cols-1 lg:grid-cols-3 gap-6">
        {/* Listings */}
        <div className="lg:col-span-2">
          <div className="flex items-center justify-between mb-4">
            <h2 className="text-base font-semibold text-[#0f172a]">
              Vehicle Inventory
              <span className="text-sm font-normal text-[#9ca3af] ml-2">({ads.length})</span>
            </h2>
          </div>

          {adsLoading ? (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              {Array.from({ length: 4 }).map((_, i) => <Skeleton key={i} className="h-48 rounded-[14px]" />)}
            </div>
          ) : ads.length === 0 ? (
            <EmptyState
              icon={<Store className="w-7 h-7 text-[#1a56db]/60" />}
              title="No listings yet"
              description="This store has not listed any vehicles."
            />
          ) : (
            <div className="grid grid-cols-1 sm:grid-cols-2 gap-4">
              {ads.map((ad) => <VehicleCard key={ad.id} vehicle={ad} />)}
            </div>
          )}
        </div>

        {/* Sidebar */}
        <div className="space-y-4">
          <div className="glass-card p-5">
            <h3 className="text-sm font-semibold text-[#0f172a] mb-4">About the Store</h3>
            {store.description && (
              <p className="text-sm text-[#6b7280] leading-relaxed mb-4">{store.description}</p>
            )}

            <div className="space-y-3">
              {store.website && (
                <a
                  href={store.website}
                  target="_blank"
                  rel="noopener noreferrer"
                  className="flex items-center gap-2 text-sm text-[#1a56db] hover:underline"
                >
                  <Globe className="w-4 h-4 shrink-0" />
                  <span className="truncate">{store.website.replace(/^https?:\/\//, '')}</span>
                </a>
              )}
              {store.phone && (
                <a href={`tel:${store.phone}`} className="flex items-center gap-2 text-sm text-[#6b7280]">
                  <Phone className="w-4 h-4 shrink-0" />
                  {store.phone}
                </a>
              )}
              {store.address && (
                <div className="flex items-start gap-2 text-sm text-[#6b7280]">
                  <MapPin className="w-4 h-4 shrink-0 mt-0.5" />
                  <span>{store.address}</span>
                </div>
              )}
            </div>

            <Button className="w-full mt-5" onClick={handleContact}>
              <MessageSquare className="w-4 h-4" />
              Contact Store
            </Button>
          </div>
        </div>
      </div>
    </div>
  );
}
