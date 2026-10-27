"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { stationsApi } from "./api";

export const stationKeys = {
  all: ["stations"] as const,
  detail: (slug: string) => ["stations", "detail", slug] as const,
  mine: ["stations", "mine"] as const,
  manage: (id: string) => ["stations", "manage", id] as const,
  offers: (id: string) => ["stations", "offers", id] as const,
  slots: (id: string, date: string) => ["stations", "slots", id, date] as const,
  myBookings: ["stations", "bookings", "mine"] as const,
  stationBookings: (id: string, all: boolean) => ["stations", "bookings", id, all] as const,
  reviews: (slug: string, page: number) => ["stations", "reviews", slug, page] as const,
  pending: ["stations", "admin", "pending"] as const,
  reports: ["stations", "admin", "reports"] as const,
};

/** A station as its owner (or staff) sees it, before approval too. */
export function useStationPreview(slug: string, enabled = true) {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: stationKeys.detail(slug), queryFn: () => stationsApi.get(slug), enabled: enabled && status === "authenticated",
    retry: false,
  });
}

export function useMyStations() {
  return useQuery({ queryKey: stationKeys.mine, queryFn: stationsApi.mine });
}

export function useManagedStation(id: string) {
  return useQuery({ queryKey: stationKeys.manage(id), queryFn: () => stationsApi.manage(id) });
}

export function useStationOffers(id: string) {
  return useQuery({ queryKey: stationKeys.offers(id), queryFn: () => stationsApi.offers(id) });
}

/** A day's booking times. Re-read every 30 seconds, as other people book too. */
export function useSlots(id: string, date: string, enabled = true) {
  return useQuery({
    queryKey: stationKeys.slots(id, date), queryFn: () => stationsApi.slots(id, date), enabled, refetchInterval: 30_000,
  });
}

/** The signed-in person's bookings (nothing is fetched for anyone else). */
export function useMyBookings() {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: stationKeys.myBookings, queryFn: stationsApi.myBookings, enabled: status === "authenticated",
    refetchInterval: 30_000,
  });
}

/** The owner's bookings inbox. Re-read every 20 seconds so new requests show up. */
export function useStationBookings(id: string, all: boolean) {
  return useQuery({
    queryKey: stationKeys.stationBookings(id, all), queryFn: () => stationsApi.stationBookings(id, all), refetchInterval: 20_000,
  });
}

/** A page of reviews, with the viewer's own when signed in. */
export function useReviews(slug: string, page: number) {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: [...stationKeys.reviews(slug, page), status === "authenticated"],
    queryFn: () => stationsApi.reviews(slug, page),
    enabled: status !== "loading",
  });
}

export function usePendingStations() {
  return useQuery({ queryKey: stationKeys.pending, queryFn: stationsApi.pending });
}

export function useReviewReports() {
  return useQuery({ queryKey: stationKeys.reports, queryFn: stationsApi.reports });
}
