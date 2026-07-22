"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { useAuthStore } from "@/lib/auth/store";
import { realtime } from "@/lib/realtime/connection";
import { auctionsApi } from "./api";

export const auctionKeys = {
  all: ["auctions"] as const,
  live: ["auctions", "live"] as const,
  mine: ["auctions", "mine"] as const,
  forAd: (adId: string) => ["auctions", "for-ad", adId] as const,
};

/**
 * The ad's auction, kept current: signed-in viewers get bids pushed over the WebSocket (each
 * push re-reads the auction); everyone else re-reads it every 10 seconds while it is live.
 */
export function useAuctionForAd(adId: string) {
  const status = useAuthStore((state) => state.status);
  const queryClient = useQueryClient();
  const query = useQuery({
    queryKey: auctionKeys.forAd(adId),
    queryFn: () => auctionsApi.forAd(adId),
    enabled: status !== "loading",
    refetchInterval: (current) =>
      status !== "authenticated" && current.state.data?.phase === "LIVE" ? 10_000 : false,
  });
  const auctionId = query.data?.id;
  const live = query.data?.phase === "LIVE" || query.data?.phase === "UPCOMING";

  useEffect(() => {
    if (status !== "authenticated" || !auctionId || !live) return;
    return realtime.subscribe(`/topic/auctions/${auctionId}`, () => {
      void queryClient.invalidateQueries({ queryKey: auctionKeys.forAd(adId) });
      void queryClient.invalidateQueries({ queryKey: auctionKeys.live });
    });
  }, [status, auctionId, live, adId, queryClient]);

  return query;
}

export function useLiveAuctions() {
  return useQuery({ queryKey: auctionKeys.live, queryFn: auctionsApi.live, refetchInterval: 30_000 });
}

/** The current time, ticking every second: for countdowns. */
export function useNow(intervalMs = 1_000) {
  const [now, setNow] = useState(() => Date.now());
  useEffect(() => {
    const timer = setInterval(() => setNow(Date.now()), intervalMs);
    return () => clearInterval(timer);
  }, [intervalMs]);
  return now;
}
