"use client";

import { useQuery } from "@tanstack/react-query";
import { useAuthStore } from "@/lib/auth/store";
import { preordersApi } from "./api";
import type { PreorderStatus } from "./types";

export const preorderKeys = {
  all: ["preorders"] as const,
  setting: (adId: string) => ["preorders", "setting", adId] as const,
  mine: ["preorders", "mine"] as const,
  inbox: (status?: PreorderStatus) => ["preorders", "inbox", status ?? "ALL"] as const,
  detail: (id: string) => ["preorders", "detail", id] as const,
};

export function usePreorderSetting(adId: string, enabled = true) {
  return useQuery({ queryKey: preorderKeys.setting(adId), queryFn: () => preordersApi.setting(adId), enabled });
}

/** The signed-in buyer's reservations (nothing is fetched for anyone else). */
export function useMyPreorders(enabled = true) {
  const status = useAuthStore((state) => state.status);
  return useQuery({ queryKey: preorderKeys.mine, queryFn: preordersApi.mine, enabled: enabled && status === "authenticated" });
}

export function usePreorderInbox(status?: PreorderStatus) {
  return useQuery({ queryKey: preorderKeys.inbox(status), queryFn: () => preordersApi.inbox(status) });
}

/** One reservation and its notes. Re-read every 20 seconds so the other side's notes show up. */
export function usePreorder(id: string) {
  return useQuery({ queryKey: preorderKeys.detail(id), queryFn: () => preordersApi.get(id), refetchInterval: 20_000 });
}
