'use client';

import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Heart } from 'lucide-react';
import Link from 'next/link';
import { Button } from '@/components/ui/button';
import { VehicleCard } from '@/components/vehicle/vehicle-card';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { CardSkeleton } from '@/components/ui/loading';
import { vehicleApi } from '@/lib/api/vehicles';

export default function SavedAdsPage() {
  const [page, setPage] = useState(1);
  const { data, isLoading } = useQuery({
    queryKey: ['my-likes', page],
    queryFn: () => vehicleApi.getMyLikes({ page: page - 1 }),
  });

  const ads = data?.content ?? [];

  return (
    <div className="container py-8">
      <h1 className="text-xl font-bold text-[#0f172a] mb-6">Saved Ads</h1>

      {isLoading ? (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
          {Array.from({ length: 6 }).map((_, i) => <CardSkeleton key={i} />)}
        </div>
      ) : ads.length === 0 ? (
        <EmptyState
          icon={<Heart className="w-7 h-7 text-[#1a56db]/60" />}
          title="No saved ads"
          description="Save vehicles you like and they'll appear here."
          action={<Link href="/vehicles"><Button>Browse Vehicles</Button></Link>}
        />
      ) : (
        <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-5">
          {ads.map((ad) => <VehicleCard key={ad.id} vehicle={ad} />)}
        </div>
      )}

      {(data?.totalPages ?? 1) > 1 && (
        <div className="flex justify-center mt-8">
          <Pagination page={page} totalPages={data?.totalPages ?? 1} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
