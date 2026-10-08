"use client";

import { useQueryClient } from "@tanstack/react-query";
import { useRouter } from "next/navigation";
import { useEffect } from "react";
import { toast } from "sonner";
import { onDealerHost } from "@/lib/api/client";
import { auctionKeys } from "@/lib/auctions/hooks";
import { chatKeys } from "@/lib/chat/cache";
import { useAuthStore } from "@/lib/auth/store";
import { notificationKeys } from "@/lib/notifications/hooks";
import { applyRealtimeEvent } from "@/lib/realtime/apply";
import { realtime } from "@/lib/realtime/connection";

const conversationOnScreen = () => /^\/messages\/([0-9a-f-]{36})/.exec(window.location.pathname)?.[1] ?? null;

/**
 * Opens the realtime connection while someone is signed in and feeds what it pushes into the
 * query cache. After every (re)connect it reloads chat and notifications, since pushes sent
 * while the socket was down are not replayed.
 */
export function RealtimeBridge() {
  const userId = useAuthStore((state) => (state.status === "authenticated" ? (state.user?.id ?? null) : null));
  const queryClient = useQueryClient();
  const router = useRouter();

  useEffect(() => {
    // Dealer sites have no live updates: their pages don't need them, and pushes link to MarketWave's pages.
    if (!userId || onDealerHost()) {
      realtime.stop();
      return;
    }
    realtime.start(userId);
    const offEvents = realtime.on((event) =>
      applyRealtimeEvent(queryClient, event, {
        me: userId,
        viewing: conversationOnScreen,
        toast: (title, description, link) =>
          toast(title, {
            description: description ?? undefined,
            action: link ? { label: "View", onClick: () => router.push(link) } : undefined,
          }),
      }),
    );
    const offConnect = realtime.onConnect(() => {
      void queryClient.invalidateQueries({ queryKey: chatKeys.all });
      void queryClient.invalidateQueries({ queryKey: notificationKeys.all });
      void queryClient.invalidateQueries({ queryKey: auctionKeys.all });
    });
    return () => {
      offEvents();
      offConnect();
    };
  }, [userId, queryClient, router]);

  return null;
}
