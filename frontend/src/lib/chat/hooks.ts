"use client";

import { useInfiniteQuery, useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { chatApi } from "./api";
import { chatKeys } from "./cache";

const useSignedIn = () => useAuthStore((state) => state.status === "authenticated");

/** Conversations with something unread, for the header badge. Kept current by pushes. */
export function useUnreadChats() {
  const signedIn = useSignedIn();
  return useQuery({ queryKey: chatKeys.unread, queryFn: chatApi.unread, enabled: signedIn, staleTime: 60_000 });
}

export function useInbox() {
  const signedIn = useSignedIn();
  return useInfiniteQuery({
    queryKey: chatKeys.inbox,
    queryFn: ({ pageParam }) => chatApi.inbox(pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled: signedIn,
  });
}

/** Re-read now and then: presence ("online") is only computed when the conversation loads. */
export function useConversation(id: string) {
  const signedIn = useSignedIn();
  return useQuery({
    queryKey: chatKeys.conversation(id),
    queryFn: () => chatApi.get(id),
    enabled: signedIn,
    refetchInterval: 60_000,
  });
}

export function useMessages(id: string) {
  const signedIn = useSignedIn();
  return useInfiniteQuery({
    queryKey: chatKeys.messages(id),
    queryFn: ({ pageParam }) => chatApi.messages(id, pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled: signedIn,
    staleTime: Infinity, // pushes keep it current; a reconnect invalidates it
  });
}

export function useConversationForAd(adId: string, enabled: boolean) {
  return useQuery({ queryKey: chatKeys.forAd(adId), queryFn: () => chatApi.forAd(adId), enabled });
}
