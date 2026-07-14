"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { billingApi } from "./api";
import type { PaymentStatus } from "./types";

export const billingKeys = {
  all: ["billing"] as const,
  entitlements: (country: string) => ["billing", "entitlements", country] as const,
  prices: (country: string) => ["billing", "prices", country] as const,
  payments: ["billing", "payments"] as const,
  payment: (id: string) => ["billing", "payment", id] as const,
  rules: ["billing", "rules"] as const,
};

/** The signed-in person's country decides prices and allowances. */
export const useBillingCountry = () => useAuthStore((state) => state.user?.country ?? "LK");

export function useEntitlements() {
  const country = useBillingCountry();
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  return useQuery({ queryKey: billingKeys.entitlements(country), queryFn: () => billingApi.entitlements(country), enabled: signedIn });
}

export function usePrices() {
  const country = useBillingCountry();
  return useQuery({ queryKey: billingKeys.prices(country), queryFn: () => billingApi.prices(country), staleTime: 10 * 60_000 });
}

export function usePayments() {
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  return useQuery({ queryKey: billingKeys.payments, queryFn: billingApi.payments, enabled: signedIn });
}

/** Polls until the gateway has reported back (its notification arrives server to server, a moment after the redirect). */
export function usePayment(id: string | null) {
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  return useQuery({
    queryKey: billingKeys.payment(id ?? ""),
    queryFn: () => billingApi.payment(id!),
    enabled: signedIn && Boolean(id),
    refetchInterval: (query) => ((query.state.data?.status as PaymentStatus | undefined) === "PENDING" ? 1_500 : false),
  });
}
