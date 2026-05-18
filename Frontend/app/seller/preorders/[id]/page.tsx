'use client';

import { use, useState } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { toast } from 'sonner';
import Link from 'next/link';
import { ArrowLeft, Send, Check, X } from 'lucide-react';
import { Button } from '@/components/ui/button';
import { StatusBadge } from '@/components/ui/badge';
import { Skeleton } from '@/components/ui/loading';
import { Avatar } from '@/components/ui/avatar';
import { preorderApi } from '@/lib/api/preorders';
import { useAuthStore } from '@/lib/store/auth-store';
import { cn } from '@/lib/utils/cn';
import { formatDistanceToNow } from 'date-fns';
import { formatCurrency } from '@/lib/utils/format';

export default function SellerPreorderDetailPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user } = useAuthStore();
  const qc = useQueryClient();
  const [content, setContent] = useState('');

  const { data: preorder, isLoading } = useQuery({
    queryKey: ['seller-preorder', id],
    queryFn: () => preorderApi.getById(id),
  });

  const { data: messages = [], isLoading: msgLoading } = useQuery({
    queryKey: ['preorder-messages', id],
    queryFn: () => preorderApi.getMessages(id),
    refetchInterval: 5_000,
  });

  const updateMutation = useMutation({
    mutationFn: (status: string) => preorderApi.update(id, { status }),
    onSuccess: () => {
      toast.success('Preorder updated');
      qc.invalidateQueries({ queryKey: ['seller-preorder', id] });
      qc.invalidateQueries({ queryKey: ['seller-preorders'] });
    },
    onError: () => toast.error('Failed to update preorder'),
  });

  const sendMutation = useMutation({
    mutationFn: () => preorderApi.sendMessage(id, content),
    onSuccess: () => {
      setContent('');
      qc.invalidateQueries({ queryKey: ['preorder-messages', id] });
    },
  });

  function handleSend(e: React.FormEvent) {
    e.preventDefault();
    if (content.trim()) sendMutation.mutate();
  }

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <div className="flex items-center gap-3 mb-5">
        <Link href="/seller/preorders" className="p-1.5 rounded-[6px] text-[#6b7280] hover:bg-black/[0.04]">
          <ArrowLeft className="w-4 h-4" />
        </Link>
        <h1 className="text-lg font-bold text-[#0f172a]">Preorder Request</h1>
      </div>

      {isLoading ? (
        <div className="glass-card p-5 mb-5 space-y-3">
          <Skeleton className="h-5 w-2/3" />
          <Skeleton className="h-4 w-1/3" />
        </div>
      ) : preorder ? (
        <div className="glass-card p-5 mb-5">
          <div className="flex items-start gap-4 mb-4">
            {preorder.vehicleAd?.media?.[0]?.url ? (
              <img
                src={preorder.vehicleAd.media[0].url}
                alt={preorder.vehicleAd.title}
                className="w-20 h-14 rounded-[8px] object-cover shrink-0"
              />
            ) : (
              <div className="w-20 h-14 rounded-[8px] bg-[#f0f4ff] shrink-0" />
            )}
            <div className="flex-1 min-w-0">
              <div className="flex items-center gap-2 mb-1">
                <p className="text-sm font-semibold text-[#0f172a] truncate">{preorder.vehicleAd?.title}</p>
                <StatusBadge status={preorder.status} />
              </div>
              {preorder.vehicleAd?.price && (
                <p className="text-sm font-medium text-[#1a56db]">
                  {formatCurrency(preorder.vehicleAd.price, preorder.vehicleAd.currency ?? 'USD')}
                </p>
              )}
              <p className="text-xs text-[#6b7280] mt-1">
                Buyer: {preorder.buyer?.firstName} {preorder.buyer?.lastName} &bull; {preorder.buyer?.email}
              </p>
            </div>
          </div>

          {preorder.notes && (
            <div className="border-t border-black/[0.06] pt-3">
              <p className="text-xs font-medium text-[#6b7280] mb-1">Buyer Notes</p>
              <p className="text-sm text-[#0f172a]">{preorder.notes}</p>
            </div>
          )}

          {preorder.status === 'PENDING' && (
            <div className="flex gap-2 mt-4 pt-3 border-t border-black/[0.06]">
              <Button
                variant="outline"
                size="sm"
                className="flex-1"
                onClick={() => updateMutation.mutate('CANCELLED')}
                loading={updateMutation.isPending}
              >
                <X className="w-3.5 h-3.5" />
                Decline
              </Button>
              <Button
                size="sm"
                className="flex-1"
                onClick={() => updateMutation.mutate('CONFIRMED')}
                loading={updateMutation.isPending}
              >
                <Check className="w-3.5 h-3.5" />
                Confirm Preorder
              </Button>
            </div>
          )}
        </div>
      ) : null}

      {/* Messages */}
      <div className="glass-card flex flex-col" style={{ height: '420px' }}>
        <div className="p-4 border-b border-black/[0.06]">
          <p className="text-sm font-semibold text-[#0f172a]">Conversation with Buyer</p>
        </div>

        <div className="flex-1 overflow-y-auto p-4 space-y-3">
          {msgLoading && Array.from({ length: 4 }).map((_, i) => (
            <div key={i} className={cn('flex gap-2', i % 2 === 0 ? 'justify-end' : '')}>
              <Skeleton className={cn('h-10 rounded-[10px]', i % 2 === 0 ? 'w-48' : 'w-64')} />
            </div>
          ))}
          {messages.map((msg) => {
            const isMine = msg.senderId === user?.id;
            return (
              <div key={msg.id} className={cn('flex gap-2', isMine ? 'justify-end' : 'justify-start')}>
                {!isMine && <Avatar size="xs" name={preorder?.buyer?.firstName} />}
                <div className={cn(
                  'max-w-[70%] px-3 py-2 rounded-[10px] text-sm',
                  isMine
                    ? 'bg-[#1a56db] text-white rounded-br-[3px]'
                    : 'bg-white border border-black/[0.07] text-[#0f172a] rounded-bl-[3px]'
                )}>
                  <p>{msg.content}</p>
                  <p className={cn('text-[10px] mt-1', isMine ? 'text-blue-200' : 'text-[#9ca3af]')}>
                    {formatDistanceToNow(new Date(msg.createdAt), { addSuffix: true })}
                  </p>
                </div>
              </div>
            );
          })}
          {messages.length === 0 && !msgLoading && (
            <div className="flex items-center justify-center h-full">
              <p className="text-sm text-[#9ca3af]">No messages yet.</p>
            </div>
          )}
        </div>

        <div className="p-3 border-t border-black/[0.06]">
          <form onSubmit={handleSend} className="flex gap-2">
            <input
              value={content}
              onChange={(e) => setContent(e.target.value)}
              placeholder="Type a message..."
              className="flex-1 glass-input h-10 px-3 text-sm"
              onKeyDown={(e) => { if (e.key === 'Enter' && !e.shiftKey) { e.preventDefault(); handleSend(e); } }}
            />
            <Button type="submit" size="icon" loading={sendMutation.isPending} disabled={!content.trim()}>
              <Send className="w-4 h-4" />
            </Button>
          </form>
        </div>
      </div>
    </div>
  );
}
