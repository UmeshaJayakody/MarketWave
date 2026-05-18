'use client';

import { use, useState, useRef, useEffect } from 'react';
import { useQuery, useMutation, useQueryClient } from '@tanstack/react-query';
import { ArrowLeft, Send, Car } from 'lucide-react';
import Link from 'next/link';
import { Avatar } from '@/components/ui/avatar';
import { Button } from '@/components/ui/button';
import { Skeleton } from '@/components/ui/loading';
import { chatApi } from '@/lib/api/chat';
import { useAuthStore } from '@/lib/store/auth-store';
import { cn } from '@/lib/utils/cn';
import { formatDistanceToNow } from 'date-fns';

export default function ChatRoomPage({ params }: { params: Promise<{ id: string }> }) {
  const { id } = use(params);
  const { user } = useAuthStore();
  const qc = useQueryClient();
  const [content, setContent] = useState('');
  const bottomRef = useRef<HTMLDivElement>(null);

  const { data: messages = [], isLoading } = useQuery({
    queryKey: ['messages', id],
    queryFn: () => chatApi.getMessages(id),
    refetchInterval: 5_000,
  });

  const sendMutation = useMutation({
    mutationFn: () => chatApi.sendMessage(id, content),
    onSuccess: () => {
      setContent('');
      qc.invalidateQueries({ queryKey: ['messages', id] });
    },
  });

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth' });
  }, [messages]);

  function handleSend(e: React.FormEvent) {
    e.preventDefault();
    if (content.trim()) sendMutation.mutate();
  }

  return (
    <div className="container py-8 max-w-2xl mx-auto">
      <div className="glass-card flex flex-col h-[calc(100vh-12rem)]">
        {/* Header */}
        <div className="flex items-center gap-3 p-4 border-b border-black/[0.06]">
          <Link href="/my/chats" className="p-1.5 rounded-[6px] text-[#6b7280] hover:bg-black/[0.04]">
            <ArrowLeft className="w-4 h-4" />
          </Link>
          <div>
            <p className="text-sm font-semibold text-[#0f172a]">Conversation</p>
            <p className="text-xs text-[#9ca3af]">#{id.slice(0, 8)}</p>
          </div>
        </div>

        {/* Messages */}
        <div className="flex-1 overflow-y-auto p-4 space-y-3">
          {isLoading && Array.from({ length: 5 }).map((_, i) => (
            <div key={i} className={cn('flex gap-2', i % 2 === 0 ? 'justify-end' : '')}>
              <Skeleton className={cn('h-10 rounded-[10px]', i % 2 === 0 ? 'w-48' : 'w-64')} />
            </div>
          ))}
          {messages.map((msg) => {
            const isMine = msg.senderId === user?.id;
            return (
              <div key={msg.id} className={cn('flex gap-2', isMine ? 'justify-end' : 'justify-start')}>
                {!isMine && <Avatar size="xs" />}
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
          <div ref={bottomRef} />
        </div>

        {/* Input */}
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
