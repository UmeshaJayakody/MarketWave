"use client";

import { useInfiniteQuery, useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { notificationsApi } from "./api";

export const notificationKeys = {
  all: ["notifications"] as const,
  unread: ["notifications", "unread"] as const,
  feed: ["notifications", "feed"] as const,
  preferences: ["notifications", "preferences"] as const,
};

const useSignedIn = () => useAuthStore((state) => state.status === "authenticated");

export function useUnreadNotifications() {
  const signedIn = useSignedIn();
  return useQuery({ queryKey: notificationKeys.unread, queryFn: notificationsApi.unreadCount, enabled: signedIn, staleTime: 60_000 });
}

/** @param enabled false until needed (the bell loads its list only when opened) */
export function useNotificationFeed(enabled = true) {
  const signedIn = useSignedIn();
  return useInfiniteQuery({
    queryKey: notificationKeys.feed,
    queryFn: ({ pageParam }) => notificationsApi.feed(pageParam),
    initialPageParam: null as string | null,
    getNextPageParam: (last) => last.nextCursor,
    enabled: signedIn && enabled,
  });
}

export function useMarkNotificationRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: notificationsApi.markRead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: notificationKeys.all }),
  });
}

export function useMarkAllNotificationsRead() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: notificationsApi.markAllRead,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: notificationKeys.all }),
  });
}

export function useNotificationPreferences() {
  const signedIn = useSignedIn();
  return useQuery({ queryKey: notificationKeys.preferences, queryFn: notificationsApi.preferences, enabled: signedIn });
}
