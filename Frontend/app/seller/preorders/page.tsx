'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import Link from 'next/link';
import { Inbox, MessageSquare, ChevronRight, Check, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { Tabs } from '@/components/ui/tabs';
import { preorderApi } from '@/lib/api/preorders';
import { formatCurrency } from '@/lib/utils/format';
import { formatDistanceToNow } from 'date-fns';
import type { Preorder } from '@/lib/types';

const STATUS_TABS = [
  { id: 'all', label: 'All' },
  { id: 'PENDING', label: 'Pending' },
  { id: 'CONFIRMED', label: 'Confirmed' },
  { id: 'CANCELLED', label: 'Cancelled' },
];

function PreorderRow({ preorder, onConfirm, onReject }: {
  preorder: Preorder;
  onConfirm: (id: string) => void;
  onReject: (id: string) => void;
}) {
  return (
    <div className="glass-card p-5">
      <div className="flex items-start gap-4">
        {preorder.vehicleAd?.media?.[0]?.url ? (
          <img
            src={preorder.vehicleAd.media[0].url}
            alt={preorder.vehicleAd.title}
            className="w-20 h-14 rounded-[10px] object-cover shrink-0"
          />
        ) : (
          <div className="w-20 h-14 rounded-[10px] bg-[#f0f4ff] shrink-0" />
        )}

        <div className="flex-1 min-w-0">
          <div className="flex items-start justify-between gap-3 mb-1">
            <div className="min-w-0">
              <p className="text-sm font-semibold text-[#0f172a] truncate">{preorder.vehicleAd?.title}</p>
              <p className="text-xs text-[#6b7280] mt-0.5">
                From: {preorder.buyer?.firstName} {preorder.buyer?.lastName}
              </p>
            </div>
            <StatusBadge status={preorder.status} />
          </div>

          {preorder.vehicleAd?.price && (
            <p className="text-sm font-medium text-[#1a56db] mb-1">
              {formatCurrency(preorder.vehicleAd.price, preorder.vehicleAd.currency ?? 'USD')}
            </p>
          )}

          {preorder.notes && (
            <p className="text-xs text-[#6b7280] line-clamp-2 mb-3">{preorder.notes}</p>
          )}

          <div className="flex items-center justify-between">
            <span className="text-xs text-[#9ca3af]">
              {formatDistanceToNow(new Date(preorder.createdAt), { addSuffix: true })}
            </span>
            <div className="flex items-center gap-2">
              {preorder.status === 'PENDING' && (
                <>
                  <Button size="sm" variant="outline" onClick={() => onReject(preorder.id)}>
                    <X className="w-3.5 h-3.5" />
                    Decline
                  </Button>
                  <Button size="sm" onClick={() => onConfirm(preorder.id)}>
                    <Check className="w-3.5 h-3.5" />
                    Confirm
                  </Button>
                </>
              )}
              <Link href={`/seller/preorders/${preorder.id}`}>
                <Button size="sm" variant="ghost">
                  <MessageSquare className="w-3.5 h-3.5" />
                  Chat
                  <ChevronRight className="w-3.5 h-3.5" />
                </Button>
              </Link>
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function SellerPreordersPage() {
  const qc = useQueryClient();
  const [activeTab, setActiveTab] = useState('all');

  const { data, isLoading } = useQuery({
    queryKey: ['seller-preorders'],
    queryFn: () => preorderApi.getSellerInbox(),
  });

  const updateMutation = useMutation({
    mutationFn: ({ id, status }: { id: string; status: string }) => preorderApi.update(id, { status }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['seller-preorders'] });
      toast.success('Preorder updated');
    },
    onError: () => toast.error('Failed to update preorder'),
  });

  const all = data?.content ?? [];
  const filtered = activeTab === 'all' ? all : all.filter((p) => p.status === activeTab);
  const pendingCount = all.filter((p) => p.status === 'PENDING').length;

  const tabs = STATUS_TABS.map((t) => ({
    ...t,
    count: t.id === 'PENDING' ? pendingCount : undefined,
  }));

  return (
    <div className="container py-8">
      <div className="max-w-3xl mx-auto">
        <div className="flex items-center gap-3 mb-6">
          <div className="w-9 h-9 rounded-xl bg-[#e8f0fe] flex items-center justify-center">
            <Inbox className="w-5 h-5 text-[#1a56db]" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-[#0f172a]">Preorder Inbox</h1>
            <p className="text-sm text-[#6b7280]">Manage reservation requests from buyers</p>
          </div>
        </div>

        <div className="mb-5">
          <Tabs tabs={tabs} activeTab={activeTab} onChange={setActiveTab} />
        </div>

        {isLoading ? (
          <div className="space-y-4">
            {Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="glass-card p-5 flex gap-4">
                <Skeleton className="w-20 h-14 rounded-[10px] shrink-0" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-4 w-3/4" />
                  <Skeleton className="h-3 w-1/2" />
                  <Skeleton className="h-3 w-1/3" />
                </div>
              </div>
            ))}
          </div>
        ) : filtered.length === 0 ? (
          <EmptyState
            icon={<Inbox className="w-7 h-7 text-[#1a56db]/60" />}
            title="No preorders"
            description={activeTab === 'all' ? 'Preorder requests from buyers will appear here.' : `No ${activeTab.toLowerCase()} preorders.`}
          />
        ) : (
          <div className="space-y-4">
            {filtered.map((p) => (
              <PreorderRow
                key={p.id}
                preorder={p}
                onConfirm={(id) => updateMutation.mutate({ id, status: 'CONFIRMED' })}
                onReject={(id) => updateMutation.mutate({ id, status: 'CANCELLED' })}
              />
            ))}
          </div>
        )}
      </div>
    </div>
  );
}
