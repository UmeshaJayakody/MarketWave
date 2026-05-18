'use client';

import { useState } from 'react';
import Link from 'next/link';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import { PlusCircle, Edit, Trash2, Eye, CheckCircle, XCircle, MoreHorizontal } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { Tabs } from '@/components/ui/tabs';
import { StatusBadge } from '@/components/ui/badge';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { TableSkeleton } from '@/components/ui/loading';
import { vehicleApi } from '@/lib/api/vehicles';
import { formatCurrency } from '@/lib/utils/format';
import Image from 'next/image';
import { Car } from 'lucide-react';

const STATUS_TABS = [
  { id: '', label: 'All' },
  { id: 'ACTIVE', label: 'Active' },
  { id: 'PENDING', label: 'Pending' },
  { id: 'DRAFT', label: 'Draft' },
  { id: 'SOLD', label: 'Sold' },
];

export default function SellerAdsPage() {
  const qc = useQueryClient();
  const [statusFilter, setStatusFilter] = useState('');
  const [page, setPage] = useState(1);

  const { data, isLoading } = useQuery({
    queryKey: ['my-ads', statusFilter, page],
    queryFn: () => vehicleApi.getMyAds({ status: statusFilter || undefined, page: page - 1 }),
  });

  const soldMutation = useMutation({
    mutationFn: (id: string) => vehicleApi.markSold(id),
    onSuccess: () => { toast.success('Marked as sold'); qc.invalidateQueries({ queryKey: ['my-ads'] }); },
  });

  const deactivateMutation = useMutation({
    mutationFn: (id: string) => vehicleApi.deactivate(id),
    onSuccess: () => { toast.success('Ad deactivated'); qc.invalidateQueries({ queryKey: ['my-ads'] }); },
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => vehicleApi.delete(id),
    onSuccess: () => { toast.success('Ad deleted'); qc.invalidateQueries({ queryKey: ['my-ads'] }); },
  });

  const ads = data?.content ?? [];
  const totalPages = data?.totalPages ?? 1;

  return (
    <div className="container py-8">
      <div className="flex items-center justify-between mb-6">
        <h1 className="text-xl font-bold text-[#0f172a]">My Listings</h1>
        <Link href="/seller/ads/create">
          <Button><PlusCircle className="w-4 h-4" />Post New Ad</Button>
        </Link>
      </div>

      <Tabs
        tabs={STATUS_TABS}
        activeTab={statusFilter}
        onChange={(id) => { setStatusFilter(id); setPage(1); }}
        className="mb-5"
      />

      {isLoading ? (
        <div className="glass-card p-4"><TableSkeleton rows={6} /></div>
      ) : ads.length === 0 ? (
        <EmptyState
          title="No listings yet"
          description="Post your first vehicle ad to start selling."
          action={
            <Link href="/seller/ads/create"><Button>Post Your First Ad</Button></Link>
          }
        />
      ) : (
        <div className="glass-card overflow-hidden">
          <div className="overflow-x-auto">
            <table className="w-full text-sm">
              <thead>
                <tr className="border-b border-black/[0.06]">
                  <th className="px-4 py-3 text-left text-xs font-medium text-[#6b7280] uppercase tracking-wide">Vehicle</th>
                  <th className="px-4 py-3 text-left text-xs font-medium text-[#6b7280] uppercase tracking-wide">Price</th>
                  <th className="px-4 py-3 text-left text-xs font-medium text-[#6b7280] uppercase tracking-wide">Status</th>
                  <th className="px-4 py-3 text-left text-xs font-medium text-[#6b7280] uppercase tracking-wide hidden sm:table-cell">Views</th>
                  <th className="px-4 py-3 text-right text-xs font-medium text-[#6b7280] uppercase tracking-wide">Actions</th>
                </tr>
              </thead>
              <tbody className="divide-y divide-black/[0.04]">
                {ads.map((ad) => {
                  const thumb = ad.media?.[0];
                  return (
                    <tr key={ad.id} className="hover:bg-white/40 transition-colors">
                      <td className="px-4 py-3">
                        <div className="flex items-center gap-3">
                          <div className="w-12 h-10 rounded-[6px] bg-[#f0f4ff] overflow-hidden shrink-0">
                            {thumb ? (
                              <img src={thumb.url} alt="" className="w-full h-full object-cover" />
                            ) : (
                              <div className="w-full h-full flex items-center justify-center">
                                <Car className="w-5 h-5 text-[#d1d5db]" />
                              </div>
                            )}
                          </div>
                          <div className="min-w-0">
                            <p className="font-medium text-[#0f172a] truncate max-w-[180px]">{ad.title}</p>
                            <p className="text-xs text-[#6b7280]">{ad.brand?.name} · {ad.year}</p>
                          </div>
                        </div>
                      </td>
                      <td className="px-4 py-3 font-semibold text-[#1a56db] tabular-nums">
                        {formatCurrency(ad.price, ad.currency)}
                      </td>
                      <td className="px-4 py-3"><StatusBadge status={ad.status} /></td>
                      <td className="px-4 py-3 text-[#6b7280] hidden sm:table-cell">{ad.views ?? 0}</td>
                      <td className="px-4 py-3">
                        <div className="flex items-center justify-end gap-1">
                          <Link href={`/vehicles/${ad.id}`}>
                            <button className="p-1.5 rounded-[6px] text-[#6b7280] hover:bg-black/[0.04] hover:text-[#374151]"><Eye className="w-4 h-4" /></button>
                          </Link>
                          <Link href={`/vehicles/${ad.id}/edit`}>
                            <button className="p-1.5 rounded-[6px] text-[#6b7280] hover:bg-black/[0.04] hover:text-[#374151]"><Edit className="w-4 h-4" /></button>
                          </Link>
                          {ad.status === 'ACTIVE' && (
                            <button
                              onClick={() => soldMutation.mutate(ad.id)}
                              className="p-1.5 rounded-[6px] text-[#059669] hover:bg-green-50"
                              title="Mark as sold"
                            >
                              <CheckCircle className="w-4 h-4" />
                            </button>
                          )}
                          <button
                            onClick={() => deleteMutation.mutate(ad.id)}
                            className="p-1.5 rounded-[6px] text-[#dc2626] hover:bg-red-50"
                          >
                            <Trash2 className="w-4 h-4" />
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {totalPages > 1 && (
        <div className="flex justify-center mt-6">
          <Pagination page={page} totalPages={totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
