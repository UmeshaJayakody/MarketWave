'use client';

import { useQuery } from '@tanstack/react-query';
import Link from 'next/link';
import { MessageSquare, Car } from 'lucide-react';
import { Avatar } from '@/components/ui/avatar';
import { EmptyState } from '@/components/ui/empty-state';
import { Skeleton } from '@/components/ui/loading';
import { chatApi } from '@/lib/api/chat';
import { useAuthStore } from '@/lib/store/auth-store';
import { cn } from '@/lib/utils/cn';
import { formatDistanceToNow } from 'date-fns';

export default function ChatsPage() {
  const { user } = useAuthStore();
  const { data: conversations = [], isLoading } = useQuery({
    queryKey: ['conversations'],
    queryFn: chatApi.getConversations,
    refetchInterval: 15_000,
  });

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <h1 className="text-xl font-bold text-[#0f172a] mb-6">Messages</h1>

      {isLoading ? (
        <div className="glass-card divide-y divide-black/[0.06]">
          {Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className="p-4 flex items-center gap-3">
              <Skeleton className="w-10 h-10 rounded-full" />
              <div className="flex-1 space-y-2">
                <Skeleton className="h-3.5 w-32" />
                <Skeleton className="h-3 w-48" />
              </div>
            </div>
          ))}
        </div>
      ) : conversations.length === 0 ? (
        <EmptyState
          icon={<MessageSquare className="w-7 h-7 text-[#1a56db]/60" />}
          title="No messages yet"
          description="Start a conversation by contacting a seller on a vehicle listing."
        />
      ) : (
        <div className="glass-card overflow-hidden divide-y divide-black/[0.06]">
          {conversations.map((conv) => {
            const otherUser = conv.otherUser;
            const unread = user?.id === conv.buyerId ? conv.buyerUnread : conv.sellerUnread;
            return (
              <Link key={conv.id} href={`/my/chats/${conv.id}`} className="flex items-center gap-3 p-4 hover:bg-white/50 transition-colors">
                <div className="relative">
                  <Avatar src={otherUser?.avatarUrl} name={`${otherUser?.firstName} ${otherUser?.lastName}`} size="md" />
                  {unread > 0 && (
                    <span className="absolute -top-1 -right-1 w-4 h-4 bg-[#1a56db] text-white text-[10px] font-bold rounded-full flex items-center justify-center">
                      {unread}
                    </span>
                  )}
                </div>
                <div className="flex-1 min-w-0">
                  <div className="flex items-center justify-between">
                    <p className="text-sm font-semibold text-[#0f172a] truncate">
                      {otherUser?.firstName} {otherUser?.lastName}
                    </p>
                    {conv.lastMessageAt && (
                      <span className="text-[10px] text-[#9ca3af] shrink-0 ml-2">
                        {formatDistanceToNow(new Date(conv.lastMessageAt), { addSuffix: true })}
                      </span>
                    )}
                  </div>
                  {conv.ad && (
                    <p className="text-xs text-[#1a56db] flex items-center gap-1 mt-0.5">
                      <Car className="w-3 h-3" />
                      {conv.ad.title}
                    </p>
                  )}
                  {conv.lastMessage && (
                    <p className={cn('text-xs truncate mt-0.5', unread > 0 ? 'text-[#374151] font-medium' : 'text-[#9ca3af]')}>
                      {conv.lastMessage}
                    </p>
                  )}
                </div>
              </Link>
            );
          })}
        </div>
      )}
    </div>
  );
}
