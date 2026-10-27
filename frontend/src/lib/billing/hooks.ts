"use client";

import { useQuery, useQueryClient } from "@tanstack/react-query";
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

/** About two minutes of asking: every 1.5 s at first, then every 3 s, then every 5 s. */
const POLLS = { fast: 10, medium: 25, max: 37 };

const pollDelay = (polls: number) =>
  polls >= POLLS.max ? false : polls < POLLS.fast ? 1_500 : polls < POLLS.medium ? 3_000 : 5_000;

/**
 * Polls until the gateway has reported back (its notification arrives server to server, a
 * moment after the redirect), backing off, and gives up after about two minutes:
 * `stillPending` then says the page should offer a refresh instead of spinning on.
 */
export function usePayment(id: string | null) {
  const signedIn = useAuthStore((state) => state.status === "authenticated");
  const queryClient = useQueryClient();
  const key = billingKeys.payment(id ?? "");
  const query = useQuery({
    queryKey: key,
    queryFn: () => billingApi.payment(id!),
    enabled: signedIn && Boolean(id),
    refetchInterval: (current) =>
      (current.state.data?.status as PaymentStatus | undefined) === "PENDING" ? pollDelay(current.state.dataUpdateCount) : false,
  });
  // Read so each poll re-renders, and with it the count below.
  void query.dataUpdatedAt;
  const polls = queryClient.getQueryState(key)?.dataUpdateCount ?? 0;
  return { ...query, stillPending: query.data?.status === "PENDING" && polls >= POLLS.max };
}
