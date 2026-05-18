'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import Link from 'next/link';
import { Search, Car, CheckCircle, XCircle, Eye } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/loading';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { Tabs } from '@/components/ui/tabs';
import { vehicleApi } from '@/lib/api/vehicles';
import { formatCurrency } from '@/lib/utils/format';

const STATUS_TABS = [
  { id: 'all', label: 'All' },
  { id: 'PENDING', label: 'Pending Review' },
  { id: 'ACTIVE', label: 'Active' },
  { id: 'REJECTED', label: 'Rejected' },
];

export default function AdminAdsPage() {
  const qc = useQueryClient();
  const [page, setPage] = useState(1);
  const [q, setQ] = useState('');
  const [statusFilter, setStatusFilter] = useState('all');

  const { data, isLoading } = useQuery({
    queryKey: ['admin-ads', page, q, statusFilter],
    queryFn: () => vehicleApi.adminGetAds({
      page: page - 1,
      q: q || undefined,
      status: statusFilter !== 'all' ? statusFilter : undefined,
    }),
    staleTime: 30_000,
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => vehicleApi.adminUpdateAd(id, { status: 'ACTIVE' }),
    onSuccess: () => { toast.success('Listing approved'); qc.invalidateQueries({ queryKey: ['admin-ads'] }); },
    onError: () => toast.error('Failed to approve'),
  });

  const rejectMutation = useMutation({
    mutationFn: (id: string) => vehicleApi.adminUpdateAd(id, { status: 'REJECTED' }),
    onSuccess: () => { toast.success('Listing rejected'); qc.invalidateQueries({ queryKey: ['admin-ads'] }); },
    onError: () => toast.error('Failed to reject'),
  });

  const ads = data?.content ?? [];
  const pendingCount = ads.filter((a) => a.status === 'PENDING').length;

  const tabs = STATUS_TABS.map((t) => ({
    ...t,
    count: t.id === 'PENDING' ? pendingCount : undefined,
  }));

  return (
    <div className="container py-8">
      <div className="flex items-center gap-3 mb-6">
        <div className="w-9 h-9 rounded-xl bg-[#dcfce7] flex items-center justify-center">
          <Car className="w-5 h-5 text-[#059669]" />
        </div>
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">Ad Moderation</h1>
          <p className="text-sm text-[#6b7280]">Review and approve vehicle listings</p>
        </div>
      </div>

      <div className="mb-4">
        <Input
          placeholder="Search listings..."
          value={q}
          onChange={(e) => setQ(e.target.value)}
          icon={<Search className="w-4 h-4" />}
        />
      </div>

      <div className="mb-5">
        <Tabs tabs={tabs} activeTab={statusFilter} onChange={setStatusFilter} />
      </div>

      {isLoading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, i) => <Skeleton key={i} className="h-20 rounded-[14px]" />)}
        </div>
      ) : ads.length === 0 ? (
        <EmptyState
          icon={<Car className="w-7 h-7 text-[#059669]/60" />}
          title="No listings found"
          description="No listings match the current filter."
        />
      ) : (
        <div className="glass-card overflow-hidden">
          <table className="w-full">
            <thead>
              <tr className="border-b border-black/[0.06]">
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Listing</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden md:table-cell">Seller</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden lg:table-cell">Price</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Status</th>
                <th className="text-right text-xs font-medium text-[#9ca3af] px-4 py-3">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-black/[0.04]">
              {ads.map((ad) => {
                const thumb = ad.media?.[0]?.url;
                return (
                  <tr key={ad.id} className="hover:bg-black/[0.015]">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        {thumb ? (
                          <img src={thumb} alt={ad.title} className="w-14 h-10 object-cover rounded-[6px] shrink-0" />
                        ) : (
                          <div className="w-14 h-10 bg-[#f0f4ff] rounded-[6px] shrink-0 flex items-center justify-center">
                            <Car className="w-4 h-4 text-[#1a56db]/30" />
                          </div>
                        )}
                        <div className="min-w-0">
                          <p className="text-sm font-medium text-[#0f172a] truncate max-w-[200px]">{ad.title}</p>
                          <p className="text-xs text-[#9ca3af]">{ad.year} &bull; {ad.country}</p>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#6b7280] hidden md:table-cell">
                      {ad.seller ? `${ad.seller.firstName} ${ad.seller.lastName}` : '—'}
                    </td>
                    <td className="px-4 py-3 text-sm font-medium text-[#1a56db] hidden lg:table-cell">
                      {ad.price ? formatCurrency(ad.price, ad.currency ?? 'USD') : '—'}
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={ad.status} />
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        <Link href={`/vehicles/${ad.id}`} target="_blank">
                          <Button size="sm" variant="ghost" title="View listing">
                            <Eye className="w-3.5 h-3.5" />
                          </Button>
                        </Link>
                        {ad.status === 'PENDING' && (
                          <>
                            <Button
                              size="sm"
                              variant="outline"
                              className="text-red-500 hover:bg-red-50"
                              onClick={() => rejectMutation.mutate(ad.id)}
                              loading={rejectMutation.isPending}
                            >
                              <XCircle className="w-3.5 h-3.5" />
                              Reject
                            </Button>
                            <Button
                              size="sm"
                              onClick={() => approveMutation.mutate(ad.id)}
                              loading={approveMutation.isPending}
                            >
                              <CheckCircle className="w-3.5 h-3.5" />
                              Approve
                            </Button>
                          </>
                        )}
                        {ad.status === 'ACTIVE' && (
                          <Button
                            size="sm"
                            variant="outline"
                            className="text-red-500 hover:bg-red-50"
                            onClick={() => rejectMutation.mutate(ad.id)}
                            loading={rejectMutation.isPending}
                          >
                            Deactivate
                          </Button>
                        )}
                      </div>
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}

      {(data?.totalPages ?? 1) > 1 && (
        <div className="flex justify-center mt-6">
          <Pagination page={page} totalPages={data!.totalPages} onPageChange={setPage} />
        </div>
      )}
    </div>
  );
}
