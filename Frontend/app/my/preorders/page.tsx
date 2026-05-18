'use client';

import { useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import Link from 'next/link';
import { ShoppingBag, MessageSquare, ChevronRight, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { Modal } from '@/components/ui/modal';
import { preorderApi } from '@/lib/api/preorders';
import { formatCurrency } from '@/lib/utils/format';
import { formatDistanceToNow } from 'date-fns';
import type { Preorder } from '@/lib/types';

function PreorderCard({ preorder, onCancel }: { preorder: Preorder; onCancel: (id: string) => void }) {
  return (
    <div className="glass-card p-5">
      <div className="flex items-start gap-4">
        {preorder.vehicleAd?.media?.[0]?.url ? (
          <img
            src={preorder.vehicleAd.media[0].url}
            alt={preorder.vehicleAd.title}
            className="w-24 h-16 rounded-[10px] object-cover shrink-0"
          />
        ) : (
          <div className="w-24 h-16 rounded-[10px] bg-[#f0f4ff] shrink-0 flex items-center justify-center">
            <ShoppingBag className="w-5 h-5 text-[#1a56db]/40" />
          </div>
        )}

        <div className="flex-1 min-w-0">
          <div className="flex items-center justify-between gap-3 mb-1">
            <h3 className="text-sm font-semibold text-[#0f172a] truncate">
              {preorder.vehicleAd?.title ?? 'Vehicle Preorder'}
            </h3>
            <StatusBadge status={preorder.status} />
          </div>

          {preorder.vehicleAd?.price && (
            <p className="text-sm font-medium text-[#1a56db] mb-2">
              {formatCurrency(preorder.vehicleAd.price, preorder.vehicleAd.currency ?? 'USD')}
            </p>
          )}

          {preorder.notes && (
            <p className="text-xs text-[#6b7280] line-clamp-2 mb-2">{preorder.notes}</p>
          )}

          <div className="flex items-center justify-between">
            <span className="text-xs text-[#9ca3af]">
              {formatDistanceToNow(new Date(preorder.createdAt), { addSuffix: true })}
            </span>
            <div className="flex items-center gap-2">
              <Link href={`/my/preorders/${preorder.id}`}>
                <Button size="sm" variant="outline">
                  <MessageSquare className="w-3.5 h-3.5" />
                  Messages
                  <ChevronRight className="w-3.5 h-3.5" />
                </Button>
              </Link>
              {preorder.status === 'PENDING' && (
                <button
                  onClick={() => onCancel(preorder.id)}
                  className="p-1.5 text-[#6b7280] hover:text-red-500 hover:bg-red-50 rounded-[6px]"
                  title="Cancel preorder"
                >
                  <X className="w-4 h-4" />
                </button>
              )}
            </div>
          </div>
        </div>
      </div>
    </div>
  );
}

export default function BuyerPreordersPage() {
  const qc = useQueryClient();
  const [cancelId, setCancelId] = useState<string | null>(null);

  const { data, isLoading } = useQuery({
    queryKey: ['my-preorders'],
    queryFn: () => preorderApi.getMyPreorders(),
  });

  const cancelMutation = useMutation({
    mutationFn: (id: string) => preorderApi.update(id, { status: 'CANCELLED' }),
    onSuccess: () => {
      toast.success('Preorder cancelled');
      qc.invalidateQueries({ queryKey: ['my-preorders'] });
      setCancelId(null);
    },
    onError: () => toast.error('Failed to cancel preorder'),
  });

  const preorders = data?.content ?? [];

  return (
    <div className="container py-8">
      <div className="max-w-2xl mx-auto">
        <div className="mb-6">
          <h1 className="text-xl font-bold text-[#0f172a]">My Preorders</h1>
          <p className="text-sm text-[#6b7280] mt-0.5">Track vehicles you have reserved or requested</p>
        </div>

        {isLoading ? (
          <div className="space-y-4">
            {Array.from({ length: 3 }).map((_, i) => (
              <div key={i} className="glass-card p-5 flex gap-4">
                <Skeleton className="w-24 h-16 rounded-[10px] shrink-0" />
                <div className="flex-1 space-y-2">
                  <Skeleton className="h-4 w-3/4" />
                  <Skeleton className="h-3 w-1/2" />
                  <Skeleton className="h-3 w-1/3" />
                </div>
              </div>
            ))}
          </div>
        ) : preorders.length === 0 ? (
          <EmptyState
            icon={<ShoppingBag className="w-7 h-7 text-[#1a56db]/60" />}
            title="No preorders"
            description="Reserve vehicles you are interested in and they will appear here."
            action={<Link href="/vehicles"><Button>Browse Vehicles</Button></Link>}
          />
        ) : (
          <div className="space-y-4">
            {preorders.map((p) => (
              <PreorderCard key={p.id} preorder={p} onCancel={setCancelId} />
            ))}
          </div>
        )}
      </div>

      <Modal
        isOpen={!!cancelId}
        onClose={() => setCancelId(null)}
        title="Cancel Preorder"
        description="Are you sure you want to cancel this preorder? This action cannot be undone."
        footer={
          <>
            <Button variant="outline" onClick={() => setCancelId(null)}>Keep it</Button>
            <Button
              variant="destructive"
              loading={cancelMutation.isPending}
              onClick={() => cancelId && cancelMutation.mutate(cancelId)}
            >
              Cancel Preorder
            </Button>
          </>
        }
      />
    </div>
  );
}
