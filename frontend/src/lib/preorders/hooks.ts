"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { preordersApi } from "./api";

export const preorderKeys = {
  all: ["preorders"] as const,
  ad: (adId: string) => ["preorders", "ad", adId] as const,
  mine: ["preorders", "mine"] as const,
  detail: (id: string) => ["preorders", "detail", id] as const,
  dealerAds: ["preorders", "dealer-ads"] as const,
  registrations: (adId: string) => ["preorders", "registrations", adId] as const,
  stats: ["preorders", "stats"] as const,
};

/** A pre-order ad's places and stages, for anyone. */
export function usePreorderAd(adId: string, enabled = true) {
  return useQuery({ queryKey: preorderKeys.ad(adId), queryFn: () => preordersApi.ad(adId), enabled });
}

/** The signed-in buyer's pre-orders (nothing is fetched for anyone else). */
export function useMyPreorders(enabled = true) {
  const status = useAuthStore((state) => state.status);
  return useQuery({ queryKey: preorderKeys.mine, queryFn: preordersApi.mine, enabled: enabled && status === "authenticated" });
}

/** One registration, its stages and messages. Re-read every 20 seconds so the other side's changes show up. */
export function usePreorder(id: string) {
  return useQuery({ queryKey: preorderKeys.detail(id), queryFn: () => preordersApi.get(id), refetchInterval: 20_000 });
}

export function useDealerPreorderAds() {
  return useQuery({ queryKey: preorderKeys.dealerAds, queryFn: preordersApi.dealerAds });
}

export function usePreorderRegistrations(adId: string) {
  return useQuery({ queryKey: preorderKeys.registrations(adId), queryFn: () => preordersApi.registrations(adId) });
}

export function usePreorderStats(enabled = true) {
  return useQuery({ queryKey: preorderKeys.stats, queryFn: preordersApi.stats, enabled });
}
