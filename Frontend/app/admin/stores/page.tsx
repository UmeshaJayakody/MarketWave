'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import Link from 'next/link';
import { Search, Store, CheckCircle, XCircle, Eye, MapPin } from 'lucide-react';
import { Input } from '@/components/ui/input';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { Avatar } from '@/components/ui/avatar';
import { Skeleton } from '@/components/ui/loading';
import { Pagination } from '@/components/ui/pagination';
import { EmptyState } from '@/components/ui/empty-state';
import { storeApi } from '@/lib/api/stores';

export default function AdminStoresPage() {
  const qc = useQueryClient();
  const [page, setPage] = useState(1);
  const [q, setQ] = useState('');

  const { data, isLoading } = useQuery({
    queryKey: ['admin-stores', page, q],
    queryFn: () => storeApi.adminGetStores({ page: page - 1, q: q || undefined }),
    staleTime: 30_000,
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) =>
      storeApi.adminUpdateStore(id, { status }),
    onSuccess: () => {
      toast.success('Store updated');
      qc.invalidateQueries({ queryKey: ['admin-stores'] });
    },
    onError: () => toast.error('Failed to update store'),
  });

  const stores = data?.content ?? [];

  return (
    <div className="container py-8">
      <div className="flex items-center gap-3 mb-6">
        <div className="w-9 h-9 rounded-xl bg-[#fdf4ff] flex items-center justify-center">
          <Store className="w-5 h-5 text-[#7c3aed]" />
        </div>
        <div>
          <h1 className="text-xl font-bold text-[#0f172a]">Store Management</h1>
          <p className="text-sm text-[#6b7280]">Verify and manage dealer stores</p>
        </div>
      </div>

      <div className="mb-5">
        <Input
          placeholder="Search stores..."
          value={q}
          onChange={(e) => setQ(e.target.value)}
          icon={<Search className="w-4 h-4" />}
        />
      </div>

      {isLoading ? (
        <div className="space-y-3">
          {Array.from({ length: 5 }).map((_, i) => <Skeleton key={i} className="h-16 rounded-[14px]" />)}
        </div>
      ) : stores.length === 0 ? (
        <EmptyState
          icon={<Store className="w-7 h-7 text-[#7c3aed]/60" />}
          title="No stores found"
          description="No stores match your search."
        />
      ) : (
        <div className="glass-card overflow-hidden">
          <table className="w-full">
            <thead>
              <tr className="border-b border-black/[0.06]">
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Store</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden md:table-cell">Owner</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3 hidden lg:table-cell">Location</th>
                <th className="text-left text-xs font-medium text-[#9ca3af] px-4 py-3">Status</th>
                <th className="text-right text-xs font-medium text-[#9ca3af] px-4 py-3">Actions</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-black/[0.04]">
              {stores.map((store) => {
                const logo = store.media?.find((m) => m.mediaType === 'LOGO')?.url;
                return (
                  <tr key={store.id} className="hover:bg-black/[0.015]">
                    <td className="px-4 py-3">
                      <div className="flex items-center gap-3">
                        {logo ? (
                          <img src={logo} alt={store.name} className="w-9 h-9 rounded-[6px] object-contain bg-white border border-[#e5e7eb] p-0.5 shrink-0" />
                        ) : (
                          <Avatar size="sm" name={store.name} />
                        )}
                        <div>
                          <p className="text-sm font-medium text-[#0f172a]">{store.name}</p>
                          <p className="text-xs text-[#9ca3af]">@{store.slug}</p>
                        </div>
                      </div>
                    </td>
                    <td className="px-4 py-3 text-xs text-[#6b7280] hidden md:table-cell">
                      {store.owner ? `${store.owner.firstName} ${store.owner.lastName}` : '—'}
                    </td>
                    <td className="px-4 py-3 hidden lg:table-cell">
                      {(store.city || store.country) ? (
                        <span className="flex items-center gap-1 text-xs text-[#9ca3af]">
                          <MapPin className="w-3 h-3" />
                          {[store.city, store.country].filter(Boolean).join(', ')}
                        </span>
                      ) : '—'}
                    </td>
                    <td className="px-4 py-3">
                      <StatusBadge status={store.status} />
                    </td>
                    <td className="px-4 py-3">
                      <div className="flex items-center justify-end gap-2">
                        <Link href={`/stores/${store.slug}`} target="_blank">
                          <Button size="sm" variant="ghost" title="View store">
                            <Eye className="w-3.5 h-3.5" />
                          </Button>
                        </Link>
                        {store.status !== 'ACTIVE' ? (
                          <Button
                            size="sm"
                            onClick={() => updateMutation.mutate({ id: store.id, status: 'ACTIVE' })}
                            loading={updateMutation.isPending}
                          >
                            <CheckCircle className="w-3.5 h-3.5" />
                            Verify
                          </Button>
                        ) : (
                          <Button
                            size="sm"
                            variant="outline"
                            className="text-red-500 hover:bg-red-50"
                            onClick={() => updateMutation.mutate({ id: store.id, status: 'SUSPENDED' })}
                            loading={updateMutation.isPending}
                          >
                            <XCircle className="w-3.5 h-3.5" />
                            Suspend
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
