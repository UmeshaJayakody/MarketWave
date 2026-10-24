"use client";

import { useQuery } from "@tanstack/react-query";
import { useSyncExternalStore } from "react";
import { useAuthStore } from "@/lib/auth/store";
import { rentalsApi } from "./api";
import { colomboToday } from "./format";

const noChanges = () => () => {};

/** Today in Sri Lanka ("2026-10-27") in the browser; null while rendering on the server. */
export function useToday(): string | null {
  return useSyncExternalStore(noChanges, () => colomboToday(new Date()), () => null);
}

export const rentalKeys = {
  vehicle: (slug: string) => ["rentals", "vehicle", slug] as const,
  busy: (id: string, from: string, to: string) => ["rentals", "busy", id, from, to] as const,
  quote: (id: string, from: string, to: string, driver: boolean) => ["rentals", "quote", id, from, to, driver] as const,
  reviews: (slug: string, page: number) => ["rentals", "reviews", slug, page] as const,
  myHost: ["rentals", "host"] as const,
  myVehicles: ["rentals", "vehicles", "mine"] as const,
  manage: (id: string) => ["rentals", "manage", id] as const,
  blocks: (id: string) => ["rentals", "blocks", id] as const,
  myBookings: ["rentals", "bookings", "mine"] as const,
  hosting: (all: boolean) => ["rentals", "bookings", "hosting", all] as const,
  pending: ["rentals", "admin", "pending"] as const,
  reports: ["rentals", "admin", "reports"] as const,
};

/** A vehicle as its owner (or staff) sees it, before approval too. */
export function useVehiclePreview(slug: string) {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: rentalKeys.vehicle(slug), queryFn: () => rentalsApi.vehicle(slug), enabled: status === "authenticated", retry: false,
  });
}

/** Taken days in a range. Re-read every minute, as owners accept other requests. */
export function useBusyDays(id: string, from: string, to: string, enabled = true) {
  return useQuery({ queryKey: rentalKeys.busy(id, from, to), queryFn: () => rentalsApi.busy(id, from, to), enabled, refetchInterval: 60_000 });
}

export function useQuote(id: string, from: string | null, to: string | null, withDriver: boolean) {
  return useQuery({
    queryKey: rentalKeys.quote(id, from ?? "", to ?? "", withDriver),
    queryFn: () => rentalsApi.quote(id, from!, to!, withDriver),
    enabled: Boolean(from && to),
    retry: false,
  });
}

export function useRentalReviews(slug: string, page: number) {
  return useQuery({ queryKey: rentalKeys.reviews(slug, page), queryFn: () => rentalsApi.reviews(slug, page) });
}

/** The signed-in person's rental profile; null until they make one. */
export function useMyHost() {
  return useQuery({ queryKey: rentalKeys.myHost, queryFn: rentalsApi.myHost });
}

export function useMyVehicles() {
  return useQuery({ queryKey: rentalKeys.myVehicles, queryFn: rentalsApi.myVehicles });
}

export function useManagedVehicle(id: string) {
  return useQuery({ queryKey: rentalKeys.manage(id), queryFn: () => rentalsApi.manage(id) });
}

export function useBlocks(id: string) {
  return useQuery({ queryKey: rentalKeys.blocks(id), queryFn: () => rentalsApi.blocks(id) });
}

export function useMyRentals() {
  const status = useAuthStore((state) => state.status);
  return useQuery({
    queryKey: rentalKeys.myBookings, queryFn: rentalsApi.myBookings, enabled: status === "authenticated", refetchInterval: 30_000,
  });
}

/** The owner's requests and bookings. Re-read every 20 seconds so new requests show up. */
export function useHosting(all: boolean) {
  return useQuery({ queryKey: rentalKeys.hosting(all), queryFn: () => rentalsApi.hosting(all), refetchInterval: 20_000 });
}

export function usePendingVehicles() {
  return useQuery({ queryKey: rentalKeys.pending, queryFn: rentalsApi.pending });
}

export function useRentalReports() {
  return useQuery({ queryKey: rentalKeys.reports, queryFn: rentalsApi.reports });
}
