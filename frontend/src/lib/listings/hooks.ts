"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { listingsApi } from "./api";

export const listingKeys = {
  taxonomy: ["taxonomy"] as const,
  models: (brandId: number) => ["taxonomy", "models", brandId] as const,
  liked: ["ads", "liked"] as const,
  mine: (status?: string) => ["ads", "mine", status ?? "ALL"] as const,
  manage: (adId: string) => ["ads", "manage", adId] as const,
};

/** Rarely changes; the API also sends Cache-Control for an hour. */
export function useTaxonomy() {
  return useQuery({ queryKey: listingKeys.taxonomy, queryFn: listingsApi.taxonomy, staleTime: 60 * 60_000 });
}

export function useModels(brandId: number | undefined) {
  return useQuery({
    queryKey: listingKeys.models(brandId ?? 0),
    queryFn: () => listingsApi.models(brandId!),
    enabled: Boolean(brandId),
    staleTime: 60 * 60_000,
  });
}

/**
 * The signed-in user's saved ads. Server-rendered pages are anonymous (so they can be
 * cached for everyone); like buttons read this one list to show the viewer's own hearts.
 */
export function useLikedAds() {
  const authenticated = useAuthStore((state) => state.status === "authenticated");
  return useQuery({ queryKey: listingKeys.liked, queryFn: () => listingsApi.liked(), enabled: authenticated, staleTime: 5 * 60_000 });
}
