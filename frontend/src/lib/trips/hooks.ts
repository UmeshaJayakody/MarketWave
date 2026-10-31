"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { tripsApi } from "./api";

export const tripKeys = {
  all: ["trips"] as const,
  bus: (slug: string) => ["trips", "bus", slug] as const,
  busy: (id: string, from: string, to: string) => ["trips", "busy", id, from, to] as const,
  reviews: (slug: string, page: number) => ["trips", "reviews", slug, page] as const,
  crew: ["trips", "crew"] as const,
  myBuses: ["trips", "buses", "mine"] as const,
  manage: (id: string) => ["trips", "manage", id] as const,
  trips: ["trips", "mine"] as const,
  trip: (id: string) => ["trips", "trip", id] as const,
  inbox: (all: boolean) => ["trips", "inbox", all] as const,
  request: (id: string) => ["trips", "request", id] as const,
  pending: ["trips", "admin", "pending"] as const,
};

/** A bus as its operator (or staff) sees it, before approval too. */
export function useBusPreview(slug: string) {
  const status = useAuthStore((state) => state.status);
  return useQuery({ queryKey: tripKeys.bus(slug), queryFn: () => tripsApi.bus(slug), enabled: status === "authenticated", retry: false });
}

/** Booked days in a range. Re-read every minute, as travellers confirm trips. */
export function useBusBusy(id: string, from: string, to: string, enabled = true) {
  return useQuery({ queryKey: tripKeys.busy(id, from, to), queryFn: () => tripsApi.busy(id, from, to), enabled, refetchInterval: 60_000 });
}

export function useCrew() {
  return useQuery({ queryKey: tripKeys.crew, queryFn: tripsApi.crew });
}

export function useMyBuses() {
  return useQuery({ queryKey: tripKeys.myBuses, queryFn: tripsApi.myBuses });
}

export function useManagedBus(id: string) {
  return useQuery({ queryKey: tripKeys.manage(id), queryFn: () => tripsApi.manage(id) });
}

/** The signed-in traveller's trips; off while signed out. */
export function useMyTrips() {
  const status = useAuthStore((state) => state.status);
  return useQuery({ queryKey: tripKeys.trips, queryFn: tripsApi.trips, enabled: status === "authenticated" });
}

/** One trip and its requests. Re-read every 20 seconds while open, so operators' prices show up. */
export function useTrip(id: string) {
  return useQuery({ queryKey: tripKeys.trip(id), queryFn: () => tripsApi.trip(id), refetchInterval: 20_000 });
}

/** The operator's trip requests. Re-read every 20 seconds so new ones show up. */
export function useTripInbox(all: boolean) {
  return useQuery({ queryKey: tripKeys.inbox(all), queryFn: () => tripsApi.inbox(all), refetchInterval: 20_000 });
}

export function useTripRequest(id: string) {
  return useQuery({ queryKey: tripKeys.request(id), queryFn: () => tripsApi.request(id), refetchInterval: 30_000 });
}

export function usePendingBuses() {
  return useQuery({ queryKey: tripKeys.pending, queryFn: tripsApi.pending });
}
